package gtnhqol.tasknh.server;

import gtnhqol.tasknh.TaskNH;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** The server options of TaskNH's config/TaskNHConfig.java, in {@code config/tasknh-server.properties}. */
public final class ServerConfig {

    /** A task with a tracked item completes once a team member carries it. */
    public static boolean itemTrackingEnabled = true;
    /** Say in chat when item tracking checks a line or completes a task. */
    public static boolean announce = true;
    /** Seconds before the same task and player can be reminded again, 0 to 3600. */
    public static int remindCooldownSeconds = 60;

    private static final String HEADER = """
            TaskNH, server side.
            item_tracking.enabled: complete tasks and check checklist lines when a team member carries the tracked item
            item_tracking.announce: say so in chat
            reminders.cooldown: seconds before the same task and player can be reminded again (0-3600)""";

    private ServerConfig() {
    }

    public static void load(Path configDir) {
        Path file = configDir.resolve(TaskNH.MODID + "-server.properties");
        Properties p = new Properties();
        if (Files.isRegularFile(file)) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(in);
            } catch (IOException | IllegalArgumentException e) {
                TaskNH.LOGGER.warn("tasknh: could not read {}", file, e);
            }
        }
        itemTrackingEnabled = bool(p, "item_tracking.enabled", true);
        announce = bool(p, "item_tracking.announce", true);
        remindCooldownSeconds = 60;
        try {
            remindCooldownSeconds = Math.max(0, Math.min(3600,
                    Integer.parseInt(p.getProperty("reminders.cooldown", "60").trim())));
        } catch (NumberFormatException e) {
            TaskNH.LOGGER.warn("tasknh: reminders.cooldown is not a number, using 60");
        }

        p.setProperty("item_tracking.enabled", String.valueOf(itemTrackingEnabled));
        p.setProperty("item_tracking.announce", String.valueOf(announce));
        p.setProperty("reminders.cooldown", String.valueOf(remindCooldownSeconds));
        try {
            Files.createDirectories(configDir);
            try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                p.store(out, HEADER);
            }
        } catch (IOException e) {
            TaskNH.LOGGER.warn("tasknh: could not write {}", file, e);
        }
    }

    private static boolean bool(Properties p, String key, boolean fallback) {
        String value = p.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value.trim());
    }
}
