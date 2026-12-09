package wtf.beatrice.hubthat.config;

import org.bukkit.configuration.ConfigurationSection;

import java.io.IOException;

final class YamlValues {
    private YamlValues() {}

    static Object get(ConfigurationSection section, String file, String path) throws IOException {
        String[] parts = path.split("\\.");
        String parent = "";
        for (int i = 0; i < parts.length - 1; i++) {
            parent = i == 0 ? parts[i] : parent + "." + parts[i];
            section = section(section, file, parts[i], parent);
            if (section == null) return null;
        }
        return section.get(parts[parts.length - 1]);
    }

    static ConfigurationSection section(ConfigurationSection parent, String file, String key, String path) throws IOException {
        Object value = parent.get(key);
        if (value == null || value instanceof ConfigurationSection) return (ConfigurationSection) value;
        throw invalid(file, path, "a mapping");
    }

    static String text(Object value, String file, String path) throws IOException {
        if (value instanceof String) return (String) value;
        throw invalid(file, path, "text");
    }

    static IOException invalid(String file, String path, String expected) {
        return new IOException(file + ": '" + path + "' must be " + expected);
    }
}
