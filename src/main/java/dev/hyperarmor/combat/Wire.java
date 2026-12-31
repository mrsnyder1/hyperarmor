package dev.hyperarmor.combat;

import dev.hyperarmor.Hyperarmor;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** What travels between client and server. */
public final class Wire {
    private Wire() {}

    /** A key the player pressed. */
    public record Action(int what) implements CustomPayload {
        public static final int CUT = 0, GUARD_UP = 1, GUARD_DOWN = 2, STEP = 3, STANCE = 4, FINISH = 64;
        public static final Id<Action> ID = new Id<>(Hyperarmor.id("action"));
        public static final PacketCodec<PacketByteBuf, Action> CODEC = PacketCodec.of((a, b) -> b.writeByte(a.what), b -> new Action(b.readByte()));
        @Override public Id<Action> getId() { return ID; }
    }

    /** The black knight has taken hold of somebody. */
    public record Grasp(int from, int to) implements CustomPayload {
        public static final Id<Grasp> ID = new Id<>(Hyperarmor.id("grasp"));
        public static final PacketCodec<PacketByteBuf, Grasp> CODEC = PacketCodec.of((g, b) -> b.writeVarInt(g.from).writeVarInt(g.to), b -> new Grasp(b.readVarInt(), b.readVarInt()));
        @Override public Id<Grasp> getId() { return ID; }
    }

    /** How many splinters somebody has in him now. */
    public record Splinters(int in, int count) implements CustomPayload {
        public static final Id<Splinters> ID = new Id<>(Hyperarmor.id("splinters"));
        public static final PacketCodec<PacketByteBuf, Splinters> CODEC = PacketCodec.of((s, b) -> b.writeVarInt(s.in).writeByte(s.count), b -> new Splinters(b.readVarInt(), b.readByte()));
        @Override public Id<Splinters> getId() { return ID; }
    }

    /** A molten rock is on its way through the air and comes down there in so many ticks. */
    public record Rock(int from, double x, double y, double z, int flight) implements CustomPayload {
        public static final Id<Rock> ID = new Id<>(Hyperarmor.id("rock"));
        public static final PacketCodec<PacketByteBuf, Rock> CODEC = PacketCodec.of((r, b) -> b.writeVarInt(r.from).writeDouble(r.x).writeDouble(r.y).writeDouble(r.z).writeByte(r.flight), b -> new Rock(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readByte()));
        @Override public Id<Rock> getId() { return ID; }
    }

    /** A boulder has left the golem's hands and will be there in so many ticks; with none, it has burst there. */
    public record Boulder(int from, double x, double y, double z, double tx, double ty, double tz, int flight) implements CustomPayload {
        public static final Id<Boulder> ID = new Id<>(Hyperarmor.id("boulder"));
        public static final PacketCodec<PacketByteBuf, Boulder> CODEC = PacketCodec.of((r, b) -> b.writeVarInt(r.from).writeDouble(r.x).writeDouble(r.y).writeDouble(r.z).writeDouble(r.tx).writeDouble(r.ty).writeDouble(r.tz).writeByte(r.flight),
            b -> new Boulder(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readByte()));
        @Override public Id<Boulder> getId() { return ID; }
    }

    /** How many marks the cyborg has on somebody now. */
    public record Marks(int on, int count) implements CustomPayload {
        public static final Id<Marks> ID = new Id<>(Hyperarmor.id("marks"));
        public static final PacketCodec<PacketByteBuf, Marks> CODEC = PacketCodec.of((s, b) -> b.writeVarInt(s.on).writeByte(s.count), b -> new Marks(b.readVarInt(), b.readByte()));
        @Override public Id<Marks> getId() { return ID; }
    }

    /** The cyborg's blade has gone through somebody; the line stays for so many ticks. With an image, he was seen beside him for a moment. */
    public record Slash(int from, int to, int lasts, boolean image) implements CustomPayload {
        public static final Id<Slash> ID = new Id<>(Hyperarmor.id("slash"));
        public static final PacketCodec<PacketByteBuf, Slash> CODEC = PacketCodec.of((s, b) -> b.writeVarInt(s.from).writeVarInt(s.to).writeByte(s.lasts).writeBoolean(s.image), b -> new Slash(b.readVarInt(), b.readVarInt(), b.readByte(), b.readBoolean()));
        @Override public Id<Slash> getId() { return ID; }
    }

    /** What a swordsman is doing. News says why it was sent. */
    public record State(int entity, int news, int stance, int cut, boolean guard, float ki, int riposte, int broken, float charge, int hot) implements CustomPayload {
        public static final int SYNC = 0, CUT = 1, DEFLECT = 2, BLOCK = 3, STEP = 4, FELL = 5, HIT = 6;       // his likeness is broken; his blade has met somebody
        public static final Id<State> ID = new Id<>(Hyperarmor.id("state"));
        public static final PacketCodec<PacketByteBuf, State> CODEC = PacketCodec.of((s, b) -> {
            b.writeVarInt(s.entity);
            b.writeByte(s.news);
            b.writeByte(s.stance);
            b.writeByte(s.cut);
            b.writeBoolean(s.guard);
            b.writeFloat(s.ki);
            b.writeByte(s.riposte);
            b.writeByte(s.broken);
            b.writeFloat(s.charge);
            b.writeByte(s.hot);
        }, b -> new State(b.readVarInt(), b.readByte(), b.readByte(), b.readByte(), b.readBoolean(), b.readFloat(), b.readByte(), b.readByte(), b.readFloat(), b.readByte()));
        @Override public Id<State> getId() { return ID; }
    }
}
