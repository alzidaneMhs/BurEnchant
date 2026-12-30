package io.github.azenenen.burenchant.pack;

import io.github.azenenen.burenchant.core.TreeReader;
import java.net.URI;
import java.net.URISyntaxException;

/**
 * The section {@code resource-pack} of {@code config.yml}.
 *
 * @param url  where players download the pack, or {@code null} to send nothing
 * @param sha1 of the file behind the link, or empty for the included pack
 */
public record PackSettings(URI url, String sha1, boolean required, Menus menus) {

    /** Who sees the menus with pictures. */
    public enum Menus {
        /** Players who loaded the pack this plugin sent. */
        AUTO,
        /** Everybody, for servers that send the pack in another way. */
        ALWAYS,
        NEVER
    }

    public static PackSettings parse(TreeReader section) {
        URI url = url(section);
        String sha1 = section.text("sha1", "").trim();
        if (!sha1.isEmpty() && !sha1.matches("[0-9a-fA-F]{40}")) {
            section.error("sha1", "must have 40 hexadecimal digits");
        }
        PackSettings settings = new PackSettings(url, sha1, section.bool("required", false),
                section.choice("menus", Menus.class, Menus.AUTO));
        section.finish();
        return settings;
    }

    private static URI url(TreeReader section) {
        String text = section.text("url", "").trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            URI url = new URI(text);
            if (("https".equals(url.getScheme()) || "http".equals(url.getScheme())) && url.getHost() != null) {
                return url;
            }
        } catch (URISyntaxException invalid) {
            // Reported below.
        }
        section.error("url", "must be a link that starts with https:// or http://");
        return null;
    }
}
