package space.calisil.proxboard;

import java.util.*;

final class IconNames {
    // Match locally. Never send an unrecognised hostname, IP or VM name to the icon provider.
    private static final Set<String> COMMON = new HashSet<>(Arrays.asList((
            "immich vaultwarden minecraft fedora zoraxy passbolt jellyfin ubuntu debian centos rocky-linux " +
            "docker adguard-home wireguard nginx-proxy-manager proxmox traccar navidrome matrix synapse " +
            "cloudflare nextcloud portainer pihole pi-hole home-assistant n8n grafana prometheus plex " +
            "paperless-ngx sonarr radarr frigate traefik caddy tailscale ntfy samba unifi alpine-linux " +
            "windows windows-11 arch-linux openwrt opnsense rustdesk gitea gitlab homepage uptime-kuma " +
            "homebridge postgresql redis mysql mariadb netbird authentik audiobookshelf element openmediavault " +
            "minio photoprism wordpress influxdb kavita bazarr speedtest-tracker transmission qbittorrent"
    ).split(" ")));

    static String resolve(String raw, Set<String> extra) {
        String name = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","-");
        String[] parts = name.split("-");
        for (int length=Math.min(5,parts.length);length>0;length--) {
            for (int i=0;i+length<=parts.length;i++) {
                String candidate=String.join("-",Arrays.copyOfRange(parts,i,i+length));
                switch (candidate) {
                    case "cloudflared": return "cloudflare";
                    case "matrix-synapse": return "matrix";
                    case "npm": return "nginx-proxy-manager";
                    case "haos": return "home-assistant";
                    case "pihole": return "pi-hole";
                    case "alpine": return "alpine-linux";
                    case "smb": return "samba";
                }
                if (COMMON.contains(candidate) || extra.contains(candidate)) return candidate;
                String base=candidate.replaceAll("[0-9]+$","");
                if (COMMON.contains(base) || extra.contains(base)) return base;
            }
        }
        return null;
    }
}
