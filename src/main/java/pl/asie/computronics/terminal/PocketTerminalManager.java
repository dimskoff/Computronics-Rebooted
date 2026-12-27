package pl.asie.computronics.terminal;

import li.cil.oc.api.Network;
import li.cil.oc.api.network.Packet;
import li.cil.oc.api.network.WirelessEndpoint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import pl.asie.computronics.Computronics;
import pl.asie.computronics.item.ItemPocketTerminal;

import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PocketTerminalManager {
    private static final Map<String, TerminalEndpoint> ENDPOINTS = new ConcurrentHashMap<>();

    private static boolean registered;

    /** Registers logout / server-stop / stale-endpoint cleanup listeners (idempotent; also called lazily). */
    public static synchronized void init() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> removeAllOf(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> clearAll());
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 20 == 0) sweepStale(e.getServer().getTickCount());
        });
    }

    public static void updateTerminal(ServerPlayer player, String terminalId, ItemStack stack) {
        if (terminalId == null || terminalId.isEmpty()) return;
        init();
        int now = player.getServer() != null ? player.getServer().getTickCount() : 0;

        TerminalEndpoint endpoint = ENDPOINTS.get(terminalId);
        // OC indexes endpoints per dimension. updateWirelessNetwork only moves an
        // existing entry in that tree, it cannot transfer it to a new one.
        if (endpoint != null && (endpoint.playerRef.get() != player || !endpoint.dimension.equals(player.level().dimension()))) {
            removeTerminal(terminalId);
            endpoint = null;
        }
        if (endpoint == null) {
            endpoint = new TerminalEndpoint(player, terminalId, stack);
            endpoint.lastSeenTick = now;
            endpoint.lastNetworkUpdateTick = now;
            try {
                Network.joinWirelessNetwork(endpoint);
                ENDPOINTS.put(terminalId, endpoint);
            } catch (RuntimeException e) {
                Computronics.LOGGER.warn("Could not join the OC wireless network", e);
            }
        } else {
            endpoint.updateState(player, stack);
            endpoint.lastSeenTick = now;
            // Only re-index in the wireless network when moved to another block or every 20 ticks.
            boolean moved = !endpoint.lastNetworkPos.equals(player.blockPosition());
            if (moved || now - endpoint.lastNetworkUpdateTick >= 20) {
                endpoint.lastNetworkPos = player.blockPosition();
                endpoint.lastNetworkUpdateTick = now;
                try {
                    Network.updateWirelessNetwork(endpoint);
                } catch (RuntimeException e) {
                    Computronics.LOGGER.warn("Could not move terminal in the OC wireless network", e);
                    removeTerminal(terminalId);
                }
            }
        }
    }

    public static void removeAllOf(UUID playerId) {
        ENDPOINTS.values().removeIf(ep -> {
            if (playerId.equals(ep.playerId)) {
                leave(ep);
                return true;
            }
            return false;
        });
    }

    public static void clearAll() {
        ENDPOINTS.values().forEach(PocketTerminalManager::leave);
        ENDPOINTS.clear();
    }

    private static void sweepStale(int now) {
        ENDPOINTS.values().removeIf(ep -> {
            ServerPlayer p = ep.playerRef.get();
            if (p == null || p.isRemoved() || p.level() != ep.registeredLevel || now - ep.lastSeenTick > 40) {
                leave(ep);
                return true;
            }
            return false;
        });
    }

    private static void leave(TerminalEndpoint ep) {
        try {
            Network.leaveWirelessNetwork(ep, ep.dimension);
        } catch (RuntimeException e) {
            Computronics.LOGGER.warn("Could not leave the OC wireless network", e);
        }
    }

    public static void removeTerminal(String terminalId) {
        if (terminalId == null || terminalId.isEmpty()) return;
        TerminalEndpoint endpoint = ENDPOINTS.remove(terminalId);
        if (endpoint != null) leave(endpoint);
    }

    public static class TerminalEndpoint implements WirelessEndpoint {
        private final WeakReference<ServerPlayer> playerRef;
        private final Level registeredLevel;
        private final ResourceKey<Level> dimension;
        private final UUID playerId;
        private int lastSeenTick;
        private int lastNetworkUpdateTick;
        private BlockPos lastNetworkPos;
        private final String terminalId;
        private WeakReference<ItemStack> stackRef;
        private BlockPos lastPos;

        public TerminalEndpoint(ServerPlayer player, String terminalId, ItemStack stack) {
            this.playerRef = new WeakReference<>(player);
            this.terminalId = terminalId;
            this.stackRef = new WeakReference<>(stack);
            this.lastPos = player.blockPosition();
            this.playerId = player.getUUID();
            this.registeredLevel = player.level();
            this.dimension = registeredLevel.dimension();
            this.lastNetworkPos = lastPos;
        }

        private void updateState(ServerPlayer player, ItemStack stack) {
            if (stackRef.get() != stack) this.stackRef = new WeakReference<>(stack);
            this.lastPos = player.blockPosition();
        }

        @Override
        public int x() {
            ServerPlayer p = playerRef.get();
            return p != null ? p.getBlockX() : lastPos.getX();
        }

        @Override
        public int y() {
            ServerPlayer p = playerRef.get();
            return p != null ? p.getBlockY() : lastPos.getY();
        }

        @Override
        public int z() {
            ServerPlayer p = playerRef.get();
            return p != null ? p.getBlockZ() : lastPos.getZ();
        }

        @Override
        public Level getWirelessLevel() {
            return registeredLevel;
        }

        @Override
        public void receivePacket(Packet packet, WirelessEndpoint sender) {
            ItemStack stack = stackRef.get();
            ServerPlayer player = playerRef.get();
            if (player == null || player.isRemoved() || !dimension.equals(player.level().dimension())
                    || stack == null || stack.isEmpty() || !ItemPocketTerminal.isActive(stack)
                    || !terminalId.equals(ItemPocketTerminal.getTerminalId(stack))) return;

            // Strict wireless port check!
            int listenPort = ItemPocketTerminal.getListeningPort(stack);
            if (packet.port() != listenPort) {
                return;
            }

            Object[] data = packet.data();
            if (data == null || data.length < 2) return;

            int argOffset;
            String target;

            String first = asText(data[0]).toLowerCase(Locale.ROOT);
            if ("pt".equals(first) || "pocket".equals(first) || "vram".equals(first) || "pager".equals(first)) {
                if (data.length < 3) return;
                target = asText(data[1]);
                argOffset = 2;
            } else {
                target = asText(data[0]);
                argOffset = 1;
            }

            boolean matches = "all".equalsIgnoreCase(target)
                    || terminalId.equalsIgnoreCase(target)
                    || (target.length() >= 4 && terminalId.toLowerCase(Locale.ROOT).startsWith(target.toLowerCase(Locale.ROOT)));

            if (!matches) return;

            String cmd = asText(data[argOffset]).toLowerCase(Locale.ROOT);

            switch (cmd) {
                case "clear" -> {
                    CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                        for (int i = 0; i < ItemPocketTerminal.SCREEN_HEIGHT; i++) {
                            tag.remove("line_" + i);
                            tag.remove("fg_line_" + i);
                        }
                    });
                }
                case "set" -> {
                    if (data.length >= argOffset + 4) {
                        int x = parseNumber(data[argOffset + 1], 1);
                        int y = parseNumber(data[argOffset + 2], 1);
                        String text = asText(data[argOffset + 3]);
                        int fg = data.length >= argOffset + 5 ? parseNumber(data[argOffset + 4], -1) : -1;
                        setLineText(stack, x, y, text, fg);
                    }
                }
                case "fill" -> {
                    if (data.length >= argOffset + 6) {
                        int x = parseNumber(data[argOffset + 1], 1);
                        int y = parseNumber(data[argOffset + 2], 1);
                        int w = parseNumber(data[argOffset + 3], 1);
                        int h = parseNumber(data[argOffset + 4], 1);
                        String ch = asText(data[argOffset + 5]);
                        int fg = data.length >= argOffset + 7 ? parseNumber(data[argOffset + 6], -1) : -1;
                        int left = Math.max(1, x), top = Math.max(1, y);
                        long right = Math.min((long) x + w, ItemPocketTerminal.SCREEN_WIDTH + 1);
                        long bottom = Math.min((long) y + h, ItemPocketTerminal.SCREEN_HEIGHT + 1);
                        if (left >= right || top >= bottom) return;
                        String line = (ch.isEmpty() ? " " : limit(ch, 1)).repeat((int) right - left);
                        for (int row = top; row < bottom; row++) setLineText(stack, left, row, line, fg);
                    }
                }
                case "print" -> {
                    if (data.length >= argOffset + 2) {
                        String text = asText(data[argOffset + 1]);
                        int fg = data.length >= argOffset + 3 ? parseNumber(data[argOffset + 2], -1) : -1;
                        scrollPrint(stack, text, fg);
                    }
                }
                case "color", "palette" -> {
                    if (data.length >= argOffset + 3) {
                        int fg = parseNumber(data[argOffset + 1], 0x00FF66);
                        int bg = parseNumber(data[argOffset + 2], 0x08150A);
                        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                            tag.putInt("fg_col", fg);
                            tag.putInt("bg_col", bg);
                        });
                    }
                }
                case "port" -> {
                    if (data.length >= argOffset + 2) {
                        int newPort = parseNumber(data[argOffset + 1], ItemPocketTerminal.defaultPort());
                        ItemPocketTerminal.setListeningPort(stack, newPort);
                    }
                }
                case "title" -> {
                    if (data.length >= argOffset + 2) {
                        String title = asText(data[argOffset + 1]);
                        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                            tag.putString("title", limit(title, ItemPocketTerminal.SCREEN_WIDTH));
                        });
                    }
                }
                case "beep" -> {
                    float pitch = 1.0f;
                    if (data.length >= argOffset + 2) {
                        pitch = (float) Math.max(0.5, Math.min(2.0, parseDouble(data[argOffset + 1], 1.0)));
                    }
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.7f, pitch);
                }
            }
        }

        private static String asText(Object value) {
            return value instanceof byte[] bytes ? new String(bytes, StandardCharsets.UTF_8) : String.valueOf(value);
        }

        private static int parseNumber(Object obj, int fallback) {
            return (int) parseDouble(obj, fallback);
        }

        private static double parseDouble(Object obj, double fallback) {
            try {
                double d = obj instanceof Number n ? n.doubleValue() : Double.parseDouble(asText(obj));
                return Double.isFinite(d) ? d : fallback;
            } catch (NumberFormatException e) {
                return fallback;
            }
        }

        private static String limit(String text, int width) {
            return text.codePointCount(0, text.length()) > width ? text.substring(0, text.offsetByCodePoints(0, width)) : text;
        }

        private static void setLineText(ItemStack stack, int x, int y, String text, int fgColor) {
            int width = ItemPocketTerminal.SCREEN_WIDTH;
            if (y < 1 || y > ItemPocketTerminal.SCREEN_HEIGHT || x > width) return;
            int rowIndex = y - 1;
            int start = Math.max(x, 1) - 1;
            int[] visible = text.codePoints().skip(Math.max(0L, 1L - x)).limit(width - start).toArray();
            if (visible.length == 0) return;
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                String existing = tag.getString("line_" + rowIndex);
                int[] cells = (existing + " ".repeat(width)).codePoints().limit(width).toArray();
                System.arraycopy(visible, 0, cells, start, visible.length);
                tag.putString("line_" + rowIndex, new String(cells, 0, width));
                if (fgColor >= 0) {
                    tag.putInt("fg_line_" + rowIndex, fgColor);
                }
            });
        }

        private static void scrollPrint(ItemStack stack, String text, int fgColor) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                for (int i = 0; i < ItemPocketTerminal.SCREEN_HEIGHT - 1; i++) {
                    String next = tag.contains("line_" + (i + 1)) ? tag.getString("line_" + (i + 1)) : "";
                    tag.putString("line_" + i, next);
                    if (tag.contains("fg_line_" + (i + 1))) {
                        tag.putInt("fg_line_" + i, tag.getInt("fg_line_" + (i + 1)));
                    } else {
                        tag.remove("fg_line_" + i);
                    }
                }
                int last = ItemPocketTerminal.SCREEN_HEIGHT - 1;
                tag.putString("line_" + last, limit(text, ItemPocketTerminal.SCREEN_WIDTH));
                if (fgColor >= 0) tag.putInt("fg_line_" + last, fgColor);
                else tag.remove("fg_line_" + last);
            });
        }
    }
}
