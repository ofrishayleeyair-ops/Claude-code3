package com.simple.adblock;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** A set of blocked domains. A domain is blocked if it, or any parent domain, is listed. */
public final class Blocklist {
    private final Set<String> domains = new HashSet<>();

    /** Accepts hosts-file lines ("0.0.0.0 ads.example.com") or plain domain lines. */
    public void load(InputStream in) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        while ((line = r.readLine()) != null) {
            int hash = line.indexOf('#');
            if (hash >= 0) line = line.substring(0, hash);
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split("\\s+");
            String host = parts.length >= 2 ? parts[1] : parts[0];
            host = host.toLowerCase();
            if (host.equals("localhost") || host.endsWith(".localdomain") || host.equals("local")
                    || host.equals("broadcasthost") || host.equals("0.0.0.0") || !host.contains(".")) {
                continue;
            }
            domains.add(host);
        }
    }

    public boolean isBlocked(String name) {
        String d = name;
        while (true) {
            if (domains.contains(d)) return true;
            int dot = d.indexOf('.');
            if (dot < 0) return false;
            d = d.substring(dot + 1);
        }
    }

    public int size() {
        return domains.size();
    }
}
