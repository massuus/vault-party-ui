package dev.massuus.vaultpartyui.client.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import dev.massuus.vaultpartyui.client.party.model.AutoAcceptMode;
import dev.massuus.vaultpartyui.client.party.model.RememberedPlayer;

/** Versioned settings with non-destructive import and atomic file replacement. */
public final class PartyUiStorage {
    public static final String FILE_NAME = "vaultpartyui.json";
    private static final int SCHEMA_VERSION = 1;
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path directory;
    private final Consumer<String> warning;
    private PartyUiData data = PartyUiData.defaults();
    private boolean readOnly;
    private boolean dirty;

    public PartyUiStorage(Path directory, Consumer<String> warning) {
        this.directory = directory;
        this.warning = warning;
        load();
    }

    public PartyUiData data() {
        return data;
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    public void setAutoAcceptMode(AutoAcceptMode mode) {
        AutoAcceptMode nextMode = mode == null ? AutoAcceptMode.OFF : mode;
        update(new PartyUiData(nextMode, data.favorites(), data.previousParty()));
    }

    public void setFavorite(UUID id, boolean favorite) {
        if (id == null) {
            return;
        }
        var favorites = new LinkedHashSet<>(data.favorites());
        if (favorite) {
            favorites.add(id);
        } else {
            favorites.remove(id);
        }
        update(new PartyUiData(data.autoAcceptMode(), favorites, data.previousParty()));
    }

    public void rememberParty(List<RememberedPlayer> members) {
        var unique = new LinkedHashMap<UUID, RememberedPlayer>();
        for (RememberedPlayer member : members) {
            if (member != null && member.isValid()) {
                unique.putIfAbsent(member.id(), member);
            }
        }

        // A solo/empty observation never replaces the last meaningful group.
        if (!unique.isEmpty()) {
            var previous = List.copyOf(unique.values());
            update(new PartyUiData(data.autoAcceptMode(), data.favorites(), previous));
        }
    }

    private void update(PartyUiData next) {
        if (data.equals(next) && !dirty) {
            return;
        }
        data = next;
        save();
    }

    private void load() {
        Path file = directory.resolve(FILE_NAME);
        if (!Files.exists(file)) {
            data = migrateLegacy();
            save();
            return;
        }

        try {
            data = readSavedData(file);
        } catch (IOException | RuntimeException failure) {
            // Never replace a damaged file or a file written by a future schema.
            readOnly = true;
            warning.accept("Cannot load " + file + "; preserving it and using session defaults: " + failure.getMessage());
        }
    }

    private PartyUiData readSavedData(Path file) throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        validateSchema(root);

        String savedMode = root.has("autoAcceptMode") ? root.get("autoAcceptMode").getAsString() : null;
        AutoAcceptMode mode = AutoAcceptMode.fromSerialized(savedMode);
        Set<UUID> favorites = readFavorites(root, file);
        List<RememberedPlayer> previous = readPreviousParty(root, file);
        return new PartyUiData(mode, favorites, previous);
    }

    private void validateSchema(JsonObject root) {
        JsonElement version = root.get("schemaVersion");
        boolean supported = version != null
                && version.isJsonPrimitive()
                && version.getAsJsonPrimitive().isNumber()
                && Integer.toString(SCHEMA_VERSION).equals(version.getAsString());
        if (!supported) {
            throw new IllegalArgumentException("unsupported schemaVersion");
        }
    }

    private Set<UUID> readFavorites(JsonObject root, Path file) {
        var favorites = new LinkedHashSet<UUID>();
        if (!root.has("favorites")) {
            return favorites;
        }
        for (JsonElement entry : root.getAsJsonArray("favorites")) {
            try {
                favorites.add(UUID.fromString(entry.getAsString()));
            } catch (RuntimeException invalid) {
                warning.accept("Skipped invalid favorite in " + file);
            }
        }
        return favorites;
    }

    private List<RememberedPlayer> readPreviousParty(JsonObject root, Path file) {
        var previous = new LinkedHashMap<UUID, RememberedPlayer>();
        if (!root.has("previousParty")) {
            return List.of();
        }
        for (JsonElement entry : root.getAsJsonArray("previousParty")) {
            try {
                JsonObject member = entry.getAsJsonObject();
                addMember(previous, member.get("id").getAsString(), member.get("name").getAsString());
            } catch (RuntimeException invalid) {
                warning.accept("Skipped invalid previous-party entry in " + file);
            }
        }
        return List.copyOf(previous.values());
    }

    private PartyUiData migrateLegacy() {
        String savedMode = String.join("", legacyLines("vaultpartyui-party-settings.txt")).trim();
        AutoAcceptMode mode = AutoAcceptMode.fromSerialized(savedMode);
        Set<UUID> favorites = importLegacyFavorites();
        List<RememberedPlayer> previous = importLegacyParty();
        return new PartyUiData(mode, favorites, previous);
    }

    private Set<UUID> importLegacyFavorites() {
        var favorites = new LinkedHashSet<UUID>();
        for (String line : legacyLines("vaultpartyui-favorites.txt")) {
            if (line.isBlank()) {
                continue;
            }
            try {
                favorites.add(UUID.fromString(line.trim()));
            } catch (IllegalArgumentException invalid) {
                warning.accept("Skipped invalid legacy favorite UUID");
            }
        }
        return favorites;
    }

    private List<RememberedPlayer> importLegacyParty() {
        var previous = new LinkedHashMap<UUID, RememberedPlayer>();
        for (String line : legacyLines("vaultpartyui-previous-party.txt")) {
            if (line.isBlank()) {
                continue;
            }
            String[] parts = line.trim().split("\\|", -1);
            try {
                if (parts.length != 2) {
                    throw new IllegalArgumentException("invalid member");
                }
                addMember(previous, parts[0], parts[1]);
            } catch (RuntimeException invalid) {
                warning.accept("Skipped invalid legacy previous-party entry");
            }
        }
        return List.copyOf(previous.values());
    }

    private static void addMember(LinkedHashMap<UUID, RememberedPlayer> members, String id, String name) {
        var member = new RememberedPlayer(UUID.fromString(id.trim()), name.trim());
        if (!member.isValid()) {
            throw new IllegalArgumentException("invalid player identity");
        }
        members.putIfAbsent(member.id(), member);
    }

    private List<String> legacyLines(String name) {
        Path file = directory.resolve(name);
        if (!Files.exists(file)) {
            return List.of();
        }
        try {
            return Files.readAllLines(file);
        } catch (IOException failure) {
            // An unreadable legacy file must not cause an incomplete migration to be saved.
            readOnly = true;
            warning.accept("Cannot read legacy file " + file + ": " + failure.getMessage());
            return List.of();
        }
    }

    private void save() {
        if (readOnly) {
            return;
        }
        dirty = true;
        Path temporary = null;
        try {
            Files.createDirectories(directory);
            JsonObject savedData = serializeData();
            temporary = Files.createTempFile(directory, "vaultpartyui-", ".tmp");
            Files.writeString(temporary, JSON.toJson(savedData) + "\n", StandardCharsets.UTF_8);
            replaceSavedFile(temporary);
            dirty = false;
        } catch (IOException failure) {
            warning.accept("Cannot save Party UI settings: " + failure.getMessage());
        } finally {
            removeTemporaryFile(temporary);
        }
    }

    private JsonObject serializeData() {
        var root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        root.addProperty("autoAcceptMode", data.autoAcceptMode().name());

        var favorites = new JsonArray();
        data.favorites().forEach(id -> favorites.add(id.toString()));
        root.add("favorites", favorites);
        root.add("previousParty", serializePreviousParty());
        return root;
    }

    private JsonArray serializePreviousParty() {
        var members = new JsonArray();
        for (RememberedPlayer member : data.previousParty()) {
            var entry = new JsonObject();
            entry.addProperty("id", member.id().toString());
            entry.addProperty("name", member.name());
            members.add(entry);
        }
        return members;
    }

    private void replaceSavedFile(Path temporary) throws IOException {
        Path file = directory.resolve(FILE_NAME);
        try {
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void removeTemporaryFile(Path temporary) {
        if (temporary == null) {
            return;
        }
        try {
            Files.deleteIfExists(temporary);
        } catch (IOException failure) {
            warning.accept("Cannot clean up Party UI temporary file: " + failure.getMessage());
        }
    }
}
