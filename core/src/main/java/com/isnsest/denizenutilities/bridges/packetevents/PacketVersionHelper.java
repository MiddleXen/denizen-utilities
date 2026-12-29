package com.isnsest.denizenutilities.bridges.packetevents;

import com.denizenscript.denizencore.objects.core.ElementTag;
import com.denizenscript.denizencore.tags.Attribute;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.protocol.ProtocolManager;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PacketVersionHelper {

    private record CachedVersion(String connection, InetAddress address, ClientVersion version) {}

    private static final Map<String, CachedVersion> addressCache = new ConcurrentHashMap<>();

    public static void cacheAddress(SocketAddress address, ClientVersion version) {
        if (address == null || version == null) return;

        String connection = cleanAddress(address.toString());
        CachedVersion cached = new CachedVersion(connection, address instanceof InetSocketAddress inet ? inet.getAddress() : null, version);
        addressCache.put(connection, cached);

        if (address instanceof InetSocketAddress inet) {
            if (inet.getAddress() != null) {
                addressCache.put(inet.getAddress().getHostAddress(), cached);
            }
            addressCache.put(inet.getHostString(), cached);
        }
    }

    public static void uncacheAddress(SocketAddress address) {
        if (address == null) return;

        String connection = cleanAddress(address.toString());
        addressCache.remove(connection);

        if (address instanceof InetSocketAddress inet) {
            if (inet.getAddress() != null) {
                releaseHost(inet.getAddress().getHostAddress(), connection);
            }
            releaseHost(inet.getHostString(), connection);
        }
    }

    private static void releaseHost(String host, String connection) {
        CachedVersion current = addressCache.get(host);
        if (current == null || !current.connection().equals(connection)) return;

        for (Map.Entry<String, CachedVersion> entry : addressCache.entrySet()) {
            CachedVersion other = entry.getValue();
            if (entry.getKey().equals(other.connection()) && current.address() != null && current.address().equals(other.address())) {
                addressCache.replace(host, current, other);
                return;
            }
        }
        addressCache.remove(host, current);
    }

    public static ClientVersion getByAddress(String rawInput) {
        if (rawInput == null || rawInput.isEmpty()) return null;

        String clean = cleanAddress(rawInput);

        CachedVersion cached = addressCache.get(clean);
        int colon = clean.lastIndexOf(':');
        if (cached == null && colon > 0) {
            cached = addressCache.get(clean.substring(0, colon));
        }

        return cached != null ? cached.version() : null;
    }

    public static ClientVersion getByUUID(UUID uuid) {
        if (uuid == null) return null;
        ProtocolManager pm = PacketEvents.getAPI().getProtocolManager();
        Object channel = pm.getChannel(uuid);
        User user = channel != null ? pm.getUser(channel) : null;
        return user != null ? user.getClientVersion() : null;
    }

    public static ElementTag format(Attribute attribute, ClientVersion version) {
        if (version == null) return null;
        if (attribute.startsWith("protocol", 2)) {
            attribute.fulfill(1);
            return new ElementTag(version.getProtocolVersion());
        }
        return new ElementTag(version.getReleaseName());
    }

    private static String cleanAddress(String str) {
        return str.startsWith("/") ? str.substring(1) : str;
    }
}