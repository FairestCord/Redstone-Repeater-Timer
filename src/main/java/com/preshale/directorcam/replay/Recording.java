package com.preshale.directorcam.replay;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** A recorded session: who was there, where they were each tick, and what happened. */
public class Recording {
    public static final String MAGIC = "DCR1";

    public static class EntityInfo {
        public String type;      // e.g. minecraft:player, minecraft:zombie
        public String name;      // player name (or "")
        public boolean player;
        public UUID uuid;        // original UUID (used for player skins)
    }

    /** One entity in one tick. */
    public static class EntFrame {
        public int entity;       // index into entities
        public double x, y, z;
        public float yaw, pitch, headYaw;
        public byte pose;
        public byte flags;       // bit 0 = started an arm swing this tick
        public int[] equip;      // 6 palette indexes (mainhand, offhand, feet, legs, chest, head) or null
    }

    public static class PyroEvent {
        public int tick;
        public String snbt;
    }

    public static class SoundEvent {
        public int tick;
        public String sound;
        public byte source;
        public double x, y, z;
        public float volume, pitch;
    }

    public String dimension = "";
    public final List<EntityInfo> entities = new ArrayList<>();
    public final List<String> palette = new ArrayList<>();   // item stacks as SNBT, index 0 = empty
    public final List<EntFrame[]> ticks = new ArrayList<>();
    public final List<PyroEvent> pyro = new ArrayList<>();
    public final List<SoundEvent> sounds = new ArrayList<>();

    public int length() {
        return ticks.size();
    }

    public void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(
                new GZIPOutputStream(Files.newOutputStream(file)), 1 << 16))) {
            out.writeUTF(MAGIC);
            out.writeInt(1);
            out.writeUTF(dimension);
            out.writeInt(entities.size());
            for (EntityInfo e : entities) {
                out.writeUTF(e.type);
                out.writeUTF(e.name);
                out.writeBoolean(e.player);
                out.writeLong(e.uuid.getMostSignificantBits());
                out.writeLong(e.uuid.getLeastSignificantBits());
            }
            out.writeInt(palette.size());
            for (String s : palette) writeString(out, s);
            out.writeInt(ticks.size());
            for (EntFrame[] tick : ticks) {
                out.writeInt(tick.length);
                for (EntFrame f : tick) {
                    out.writeInt(f.entity);
                    out.writeDouble(f.x);
                    out.writeDouble(f.y);
                    out.writeDouble(f.z);
                    out.writeFloat(f.yaw);
                    out.writeFloat(f.pitch);
                    out.writeFloat(f.headYaw);
                    out.writeByte(f.pose);
                    out.writeByte(f.flags);
                    out.writeBoolean(f.equip != null);
                    if (f.equip != null) for (int i = 0; i < 6; i++) out.writeInt(f.equip[i]);
                }
            }
            out.writeInt(pyro.size());
            for (PyroEvent p : pyro) {
                out.writeInt(p.tick);
                writeString(out, p.snbt);
            }
            out.writeInt(sounds.size());
            for (SoundEvent s : sounds) {
                out.writeInt(s.tick);
                out.writeUTF(s.sound);
                out.writeByte(s.source);
                out.writeDouble(s.x);
                out.writeDouble(s.y);
                out.writeDouble(s.z);
                out.writeFloat(s.volume);
                out.writeFloat(s.pitch);
            }
        }
    }

    public static Recording read(Path file) throws IOException {
        Recording r = new Recording();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(Files.newInputStream(file)), 1 << 16))) {
            if (!MAGIC.equals(in.readUTF())) throw new IOException("Not a Director Cam recording");
            in.readInt(); // version
            r.dimension = in.readUTF();
            int ne = in.readInt();
            for (int i = 0; i < ne; i++) {
                EntityInfo e = new EntityInfo();
                e.type = in.readUTF();
                e.name = in.readUTF();
                e.player = in.readBoolean();
                e.uuid = new UUID(in.readLong(), in.readLong());
                r.entities.add(e);
            }
            int np = in.readInt();
            for (int i = 0; i < np; i++) r.palette.add(readString(in));
            int nt = in.readInt();
            for (int t = 0; t < nt; t++) {
                int n = in.readInt();
                EntFrame[] tick = new EntFrame[n];
                for (int i = 0; i < n; i++) {
                    EntFrame f = new EntFrame();
                    f.entity = in.readInt();
                    f.x = in.readDouble();
                    f.y = in.readDouble();
                    f.z = in.readDouble();
                    f.yaw = in.readFloat();
                    f.pitch = in.readFloat();
                    f.headYaw = in.readFloat();
                    f.pose = in.readByte();
                    f.flags = in.readByte();
                    if (in.readBoolean()) {
                        f.equip = new int[6];
                        for (int k = 0; k < 6; k++) f.equip[k] = in.readInt();
                    }
                    tick[i] = f;
                }
                r.ticks.add(tick);
            }
            int npy = in.readInt();
            for (int i = 0; i < npy; i++) {
                PyroEvent p = new PyroEvent();
                p.tick = in.readInt();
                p.snbt = readString(in);
                r.pyro.add(p);
            }
            int ns = in.readInt();
            for (int i = 0; i < ns; i++) {
                SoundEvent s = new SoundEvent();
                s.tick = in.readInt();
                s.sound = in.readUTF();
                s.source = in.readByte();
                s.x = in.readDouble();
                s.y = in.readDouble();
                s.z = in.readDouble();
                s.volume = in.readFloat();
                s.pitch = in.readFloat();
                r.sounds.add(s);
            }
        }
        return r;
    }

    /** Quick read of just the length, for the recordings list. */
    public static int peekLength(Path file) {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(Files.newInputStream(file))))) {
            if (!MAGIC.equals(in.readUTF())) return -1;
            in.readInt();
            in.readUTF();
            int ne = in.readInt();
            for (int i = 0; i < ne; i++) {
                in.readUTF();
                in.readUTF();
                in.readBoolean();
                in.readLong();
                in.readLong();
            }
            int np = in.readInt();
            for (int i = 0; i < np; i++) readString(in);
            return in.readInt();
        } catch (IOException e) {
            return -1;
        }
    }

    private static void writeString(DataOutputStream out, String s) throws IOException {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        out.writeInt(b.length);
        out.write(b);
    }

    private static String readString(DataInputStream in) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > 16_000_000) throw new IOException("Bad string length");
        byte[] b = new byte[n];
        in.readFully(b);
        return new String(b, StandardCharsets.UTF_8);
    }
}
