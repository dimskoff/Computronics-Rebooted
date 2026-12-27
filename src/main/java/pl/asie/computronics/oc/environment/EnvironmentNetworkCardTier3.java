package pl.asie.computronics.oc.environment;

import com.typesafe.config.Config;
import li.cil.oc.api.API;
import li.cil.oc.api.Network;
import li.cil.oc.api.component.RackBusConnectable;
import li.cil.oc.api.internal.Rack;
import li.cil.oc.api.UnrecoverablePersistanceException;
import li.cil.oc.api.machine.Arguments;
import li.cil.oc.api.machine.Callback;
import li.cil.oc.api.machine.Context;
import li.cil.oc.api.machine.MachineHost;
import li.cil.oc.api.network.EnvironmentHost;
import li.cil.oc.api.network.Message;
import li.cil.oc.api.network.Node;
import li.cil.oc.api.network.Packet;
import li.cil.oc.api.network.Visibility;
import li.cil.oc.api.prefab.AbstractManagedEnvironment;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import pl.asie.computronics.config.ComputronicsConfig;
import pl.asie.computronics.oc.OCData;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Tier 3 ("jumbo frame") wired network card, component "modem". */
public class EnvironmentNetworkCardTier3 extends AbstractManagedEnvironment implements RackBusConnectable {
    public static final int MAX_OPEN_PORTS = 64;
    /** Hardcoded energy cost: base per packet plus per KiB of payload. */
    public static final double ENERGY_PER_PACKET = 0.2;
    public static final double ENERGY_PER_KIB = 0.1;

    protected final EnvironmentHost host;
    protected final Set<Integer> openPorts = ConcurrentHashMap.newKeySet();
    private record WakeSettings(String message, boolean fuzzy) {}
    private volatile WakeSettings wakeSettings = new WakeSettings(null, false);

    public EnvironmentNetworkCardTier3(EnvironmentHost host) {
        this.host = host;
        setNode(Network.newNode(this, host instanceof Rack ? Visibility.Neighbors : Visibility.Network)
                .withComponent("modem", Visibility.Neighbors)
                .withConnector()
                .create());
    }

    private static int maxPacketSize() {
        return packetLimit(ComputronicsConfig.SERVER.jumboFramesMaxPacketSize.get(), API.config);
    }

    static int packetLimit(int cardLimit, Config oc) {
        // OC enforces this limit inside Network.newPacket before the card sees the packet.
        String key = "misc.maxNetworkPacketSize";
        return oc != null && oc.hasPath(key) ? Math.min(cardLimit, Math.max(0, oc.getInt(key))) : cardLimit;
    }

    protected int checkPort(int port) {
        if (port < 1 || port > 65535) throw new IllegalArgumentException("invalid port number");
        return port;
    }

    @Callback(doc = "function(port:number):boolean -- Opens the specified port.")
    public Object[] open(Context context, Arguments args) {
        int port = checkPort(args.checkInteger(0));
        if (openPorts.contains(port)) return new Object[]{false};
        if (openPorts.size() >= MAX_OPEN_PORTS) throw new IllegalArgumentException("too many open ports");
        return new Object[]{openPorts.add(port)};
    }

    @Callback(doc = "function([port:number]):boolean -- Closes the specified port (default: all ports).")
    public Object[] close(Context context, Arguments args) {
        if (args.count() == 0) {
            boolean closed = !openPorts.isEmpty();
            openPorts.clear();
            return new Object[]{closed};
        }
        return new Object[]{openPorts.remove(checkPort(args.checkInteger(0)))};
    }

    @Callback(direct = true, doc = "function(port:number):boolean -- Whether the specified port is open.")
    public Object[] isOpen(Context context, Arguments args) {
        return new Object[]{openPorts.contains(checkPort(args.checkInteger(0)))};
    }

    @Callback(direct = true, doc = "function():boolean -- Whether this card has wireless networking capability.")
    public Object[] isWireless(Context context, Arguments args) {
        return new Object[]{false};
    }

    @Callback(direct = true, doc = "function():boolean -- Whether this card has wired networking capability.")
    public Object[] isWired(Context context, Arguments args) {
        return new Object[]{true};
    }

    @Callback(direct = true, doc = "function():number -- Gets the maximum packet size in bytes.")
    public Object[] maxPacketSize(Context context, Arguments args) {
        return new Object[]{maxPacketSize()};
    }

    @Callback(direct = true, doc = "function():number -- Gets the maximum number of open ports.")
    public Object[] maxOpenPorts(Context context, Arguments args) {
        return new Object[]{MAX_OPEN_PORTS};
    }

    @Callback(doc = "function(address:string, port:number, data...):boolean -- Sends data to the specified address.")
    public Object[] send(Context context, Arguments args) {
        String target = args.checkString(0);
        int port = checkPort(args.checkInteger(1));
        return transmit(target, port, extractPayload(args, 2));
    }

    @Callback(doc = "function(port:number, data...):boolean -- Broadcasts data on the specified port.")
    public Object[] broadcast(Context context, Arguments args) {
        int port = checkPort(args.checkInteger(0));
        return transmit(null, port, extractPayload(args, 1));
    }

    private Object[] transmit(String target, int port, Object[] payload) {
        // Source is always this card's own address: no spoofing.
        Packet packet = Network.newPacket(node().address(), target, port, payload);
        int size = packet.size();
        if (size > maxPacketSize()) {
            throw new IllegalArgumentException("packet too big (max " + maxPacketSize() + ")");
        }
        if (!OCData.tryConsume(node(), ENERGY_PER_PACKET + ENERGY_PER_KIB * size / 1024.0)) {
            return new Object[]{false, "not enough energy"};
        }
        if (host instanceof Rack) node().sendToNeighbors("network.message", packet);
        else node().sendToReachable("network.message", packet);
        return new Object[]{true};
    }

    private Object[] extractPayload(Arguments args, int startIndex) {
        int count = args.count() - startIndex;
        if (count <= 0) return new Object[0];
        Object[] arr = new Object[count];
        for (int i = 0; i < count; i++) arr[i] = args.checkAny(startIndex + i);
        return arr;
    }

    @Callback(direct = true, doc = "function():string, boolean -- Gets the wake-up message and fuzzy flag.")
    public Object[] getWakeMessage(Context context, Arguments args) {
        WakeSettings settings = wakeSettings;
        return new Object[]{settings.message(), settings.fuzzy()};
    }

    @Callback(doc = "function(message:string[, fuzzy:boolean]):string, boolean -- Sets the wake-up message (nil to disable) and returns the previous settings.")
    public Object[] setWakeMessage(Context context, Arguments args) {
        WakeSettings old = wakeSettings;
        String next = args.optAny(0, null) == null ? null : args.checkString(0);
        wakeSettings = new WakeSettings(next, args.optBoolean(1, old.fuzzy()));
        if (host != null) host.markChanged();
        return new Object[]{old.message(), old.fuzzy()};
    }

    @Override
    public void onDisconnect(Node node) {
        super.onDisconnect(node);
        if (node == this.node()) openPorts.clear();
    }

    @Override
    public void onMessage(Message message) {
        super.onMessage(message);
        String name = message.name();
        if (("computer.stopped".equals(name) || "computer.started".equals(name)) && node().isNeighborOf(message.source())) {
            openPorts.clear();
        }
        if ("network.message".equals(name) && message.data() != null && message.data().length > 0
                && message.data()[0] instanceof Packet packet) {
            receivePacket(packet);
        }
    }

    @Override
    public void receivePacket(Packet packet) {
        if (node() == null || node().address() == null) return;
        if (node().address().equals(packet.source())) return;
        if (packet.destination() != null && !packet.destination().equals(node().address())) return;

        Object[] data = packet.data();
        if (openPorts.contains(packet.port())) {
            node().sendToReachable("computer.signal", modemSignal(packet.source(), packet.port(), data));
        }
        WakeSettings settings = wakeSettings;
        if (matchesWake(settings.message(), settings.fuzzy(), data)) wake();
    }

    static Object[] modemSignal(String source, int port, Object[] data) {
        // Machine.onMessage inserts the local address after the signal name.
        Object[] signal = new Object[4 + (data == null ? 0 : data.length)];
        signal[0] = "modem_message";
        signal[1] = source;
        signal[2] = port;
        signal[3] = 0.0;
        if (data != null) System.arraycopy(data, 0, signal, 4, data.length);
        return signal;
    }

    static boolean matchesWake(String expected, boolean fuzzy, Object[] data) {
        // As in OC, fuzzy allows extra packet parts, never a partial string match.
        if (expected == null || data == null || data.length == 0 || (!fuzzy && data.length != 1)) return false;
        Object first = data[0];
        return expected.equals(first instanceof byte[] bytes ? new String(bytes, StandardCharsets.UTF_8) : first);
    }

    /** Same approach as OC's network card: start the hosting machine, or ask neighbors to start. */
    private void wake() {
        if (host instanceof Context ctx) {
            ctx.start();
        } else if (host instanceof MachineHost mh && mh.machine() != null) {
            mh.machine().start();
        } else {
            node().sendToNeighbors("computer.start");
        }
    }

    @Override
    public void loadData(DataComponentHolder holder) throws UnrecoverablePersistanceException {
        super.loadData(holder);
        CompoundTag tag = OCData.read(holder);
        openPorts.clear();
        for (int p : tag.getIntArray("openPorts")) {
            if (p >= 1 && p <= 65535 && openPorts.size() < MAX_OPEN_PORTS) openPorts.add(p);
        }
        wakeSettings = new WakeSettings(tag.contains("wakeMessage") ? tag.getString("wakeMessage") : null,
                tag.getBoolean("wakeMessageFuzzy"));
    }

    @Override
    public void saveData(MutableDataComponentHolder holder) {
        super.saveData(holder);
        OCData.write(holder, tag -> {
            tag.putIntArray("openPorts", openPorts.stream().mapToInt(Integer::intValue).toArray());
            WakeSettings settings = wakeSettings;
            if (settings.message() != null) tag.putString("wakeMessage", settings.message());
            else tag.remove("wakeMessage");
            tag.putBoolean("wakeMessageFuzzy", settings.fuzzy());
        });
    }
}
