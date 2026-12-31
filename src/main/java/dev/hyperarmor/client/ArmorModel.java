package dev.hyperarmor.client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.joml.Vector3f;

/** A .har file (scripts/export_armor.py). Bones listed as sided also appear mirrored, under their name plus "_r". */
final class ArmorModel {
    record Bone(Group[] groups, boolean mirrored) {}

    /** One material's quads: positions and uvs by vertex, normals by corner. */
    record Group(String texture, String detail, int kind, int color, int roughMetal, ByteBuffer data, int vertices, int quads) {
        float x(int v) { return data.getFloat(v * 12); }
        float y(int v) { return data.getFloat(v * 12 + 4); }
        float z(int v) { return data.getFloat(v * 12 + 8); }
        float u(int v) { return data.getFloat(vertices * 12 + v * 8); }
        float v(int v) { return data.getFloat(vertices * 12 + v * 8 + 4); }
        int index(int corner) { return data.getInt(vertices * 20 + corner * 4); }
        int normal(int corner) { return data.getInt(vertices * 20 + quads * 16 + corner * 4); }
    }

    private static final Map<String, ArmorModel> ALL = new HashMap<>();
    final Map<String, Bone> bones = new HashMap<>();
    final Map<String, Vector3f> pivots = new HashMap<>();

    /** All of a suit, 30 to 90 MB, read afresh. */
    static ArmorModel read(String suit) { return new ArmorModel(suit); }
    static ArmorModel simple(String suit) { return ALL.computeIfAbsent(suit + "_lod", ArmorModel::new); }

    /** The light version of the mesh called "suit/bone". */
    static Bone mesh(String name) { return simple(name.substring(0, name.indexOf('/'))).bones.get(Outfit.bone(name)); }

    private ArmorModel(String name) {
        ByteBuffer in;
        try (InputStream stream = ArmorModel.class.getResourceAsStream("/assets/hyperarmor/armor/" + name + ".har")) {
            in = ByteBuffer.wrap(stream.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        if (in.getInt() != 0x31524148) throw new IllegalStateException("Not an armour mesh");
        for (int parts = in.getInt(); parts > 0; parts--) {
            String bone = string(in);
            pivots.put(bone, new Vector3f(in.getFloat(), in.getFloat(), in.getFloat()));
            boolean sided = in.getInt() == 1;
            Group[] groups = new Group[in.getInt()];
            for (int g = 0; g < groups.length; g++) {
                String texture = string(in), detail = string(in);
                int color = in.getInt(), roughMetal = in.getInt(), vertices = in.getInt(), quads = in.getInt(), size = vertices * 20 + quads * 32;
                groups[g] = new Group(texture, detail, 255 - (color >>> 24), color | 0xff000000, roughMetal, in.slice(in.position(), size).order(ByteOrder.LITTLE_ENDIAN), vertices, quads);
                in.position(in.position() + size);
            }
            bones.put(bone, new Bone(groups, false));
            if (sided) bones.put(bone + "_r", new Bone(groups, true));
        }
    }

    private static String string(ByteBuffer in) {
        byte[] b = new byte[in.getShort()];
        in.get(b);
        return new String(b, StandardCharsets.UTF_8);
    }

    static Vector3f normal(int packed) {
        float x = (short) packed / 32767f, y = (short) (packed >> 16) / 32767f, z = 1 - Math.abs(x) - Math.abs(y);
        if (z < 0) {
            float t = x;
            x = (1 - Math.abs(y)) * (x >= 0 ? 1 : -1);
            y = (1 - Math.abs(t)) * (y >= 0 ? 1 : -1);
        }
        return new Vector3f(x, y, z).normalize();
    }

    static int pack(float x, float y, float z) {
        float l = Math.max(Math.abs(x) + Math.abs(y) + Math.abs(z), 1e-9f), a = x / l, b = y / l;
        if (z < 0) {
            float t = a;
            a = (1 - Math.abs(b)) * (a >= 0 ? 1 : -1);
            b = (1 - Math.abs(t)) * (b >= 0 ? 1 : -1);
        }
        return Math.round(a * 32767) & 0xffff | Math.round(b * 32767) << 16;
    }

    /** Octahedral coordinates are symmetric: flipping x in space flips x in the code. */
    static int mirrorNormal(int packed) { return -(short) packed & 0xffff | packed & 0xffff0000; }
}
