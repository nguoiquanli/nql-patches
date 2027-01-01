// SPDX-License-Identifier: GPL-3.0-only
package cv.nguoiquanli.nqlpatches.patches.botslab;

import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Discover AOT widget builders before any patch writes to the image. */
public final class BotslabResolver {
    private BotslabResolver() {}
    private static int hex(String s) { return (int) Long.parseLong(s, 16); }

    // Mask linker distances, pool/field offsets and class IDs in the search only.
    // A write still requires a separate old-word check. Keep local branch targets.
    static int normalize(int x) {
        if ((x >>> 26) == 37) return 0x94000000;
        if ((x >>> 26) == 5 && Math.abs((x << 6) >> 6) >= 8192) return 0x14000000;
        int kind = x & 0xffc00000;
        if (kind == 0xfd400000 || kind == 0xf9400000 || (x & 0xffc003e0) == 0x91400360)
            return x & ~0x3ffc00;
        switch (x & 0xffe0001f) {
            case 0xd2800002: case 0xf2a00002: case 0xd2800011: case 0xf2a00011:
                return x & ~0x1fffe0;
        }
        switch (x & 0xffe00000) {
            case 0xb8400000: case 0xb8000000: case 0xf8400000: case 0xf8000000:
                return x & ~0x1ff000;
        }
        return x;
    }

    private static final class Window {
        final String key;
        final int ref, prefix, length, first, second;
        final long fingerprint;
        int address;
        Window(String row) {
            String[] f = row.split(" ");
            key = f[0]; ref = hex(f[1]); prefix = Integer.parseInt(f[2]);
            length = Integer.parseInt(f[3]); first = hex(f[4]); second = hex(f[5]);
            fingerprint = (Long.parseLong(f[6].substring(0, f[6].length()-1), 16) << 4)
                    | Character.digit(f[6].charAt(f[6].length()-1), 16);
        }
        void match(ByteBuffer b, int p, int limit) {
            if (p + length*4 > limit || normalize(b.getInt(p+4)) != second) return;
            long h = 1;
            for (int i=0; i<length; i++) h = h*31 + (normalize(b.getInt(p+i*4)) & 0xffffffffL);
            if (h != fingerprint) return;
            if (address == 0) address = p+prefix;
            else if (!key.equals("CHANNEL") || !sameChannel(b, address, p+prefix)) address = -1;
        }
    }

    private static int dest(ByteBuffer b, int site) {
        return site + ((b.getInt(site) << 6) >> 4);
    }

    private static boolean sameChannel(ByteBuffer b, int a, int c) {
        return a > 0 && b.getInt(a+36) == b.getInt(c+36) && b.getInt(a+40) == b.getInt(c+40)
            && b.getInt(a+64) == b.getInt(c+64) && dest(b,a+68) == dest(b,c+68);
    }

    private static int bucket(int op) { return (op ^ (op >>> 16)) & 65535; }
    private static int scan(ByteBuffer b, List<Window> all) throws IOException {
        if (b.limit()<128 || b.getInt(0)!=0x464c457f || b.getShort(4)!=0x102 || b.getShort(18)!=183)
            throw new IOException("Expected a little-endian ARM64 Flutter image");
        Map<Integer,List<Window>> index = new HashMap<>();
        boolean[] present = new boolean[65536];
        for (Window w:all) {
            present[bucket(w.first)] = true;
            index.computeIfAbsent(w.first, k -> new ArrayList<>()).add(w);
        }
        long start = b.getLong(32);
        int count = b.getShort(56)&65535, stride = b.getShort(54)&65535, text = b.limit();
        if (start<64 || stride<56 || start>b.limit()-(long)count*stride) throw new IOException("Invalid ELF headers");
        for (int i=0;i<count;i++) {
            int h = (int)start + i*stride;
            if (b.getInt(h)!=1 || (b.getInt(h+4)&1)==0) continue;
            long from=b.getLong(h+8), size=b.getLong(h+32);
            if (size<8 || from<0 || from>b.limit()-size || (from&3)!=0) throw new IOException("Invalid executable segment");
            text=Math.min(text,(int)from);
            int end=(int)(from+size);
            for (int p=(int)from; p<=end-8;p+=4) {
                int x=normalize(b.getInt(p));
                if (!present[bucket(x)]) continue;
                List<Window> candidates=index.get(x);
                if (candidates!=null) for (Window w:candidates) w.match(b,p,end);
            }
        }
        if (text==b.limit()) throw new IOException("No executable segment");
        return text;
    }

    private static void row(StringBuilder out, int pc, int old, int op) {
        if (old!=op) out.append(Integer.toHexString(pc)).append(' ').append(Integer.toHexString(old))
                .append(' ').append(Integer.toHexString(op)).append('\n');
    }

    private static int address(List<Window> list, String key) {
        for (Window w:list) if (w.key.equals(key)) return w.address;
        return 0;
    }

    private static String resolve(ByteBuffer b, List<Window> windows, String name, String plan) {
        boolean slot=name.equals("ORDERS") || name.equals("OFFERS");
        String key=slot ? "ROW_LOOP" : name;
        int root=address(windows,"ROW_LOOP"), icons=address(windows,"ICONS");
        if (key.equals("ROW_LOOP") && (root<=0 || icons<=0)) return null;
        int empty=address(windows,"SINGLE_TAB");
        StringBuilder out=new StringBuilder();
        for (String line:plan.trim().split("\n")) {
            String[] f=line.trim().split(" ");
            int ref=hex(f[0]), old=hex(f[1]), op=hex(f[2]);
            Window anchor=null;
            for (Window w:windows) if (w.key.equals(key) && w.ref<=ref && (anchor==null || w.ref>anchor.ref)) anchor=w;
            if (anchor==null || anchor.address<=0 || ref-anchor.ref+anchor.prefix>=4*anchor.length) return null;
            int pc=anchor.address+ref-anchor.ref;
            int original=b.getInt(pc);
            if (!slot && original!=old && !((old>>>26)==37 && (original>>>26)==37)
                    && !((old&0xffe0001f)==0xd2800011 && normalize(old)==normalize(original))
                    && !((old&0xffe0001f)==0xf2a00011 && normalize(old)==normalize(original))
                    && !((old&0xffc00000)==0xf9400000 && normalize(old)==normalize(original))) return null;
            if (op==0xf9633760) {
                if (empty<=0) return null;
                op=b.getInt(empty+4);
                if ((op & 0xffc003ff)!=0xf9400360) return null;
            }
            // Read both current key loads from _DrawerIcon, never transplant pool indices.
            if (key.equals("ROW_LOOP")) {
                int delta=pc-root;
                if (delta==0x2b4 || delta==0x2b8) op=b.getInt(icons+delta-0x2b4);
                if (delta==0x54c || delta==0x550) op=b.getInt(icons+44+delta-0x54c);
            }
            row(out,pc,slot ? old : original,op);
        }
        return out.toString();
    }
    private static String settings(ByteBuffer b, int text, List<Window> windows) {
        int classic=address(windows,"CLASSIC"), modern=address(windows,"MODERN");
        int taps=address(windows,"TAPS"), channel=address(windows,"CHANNEL");
        if (classic<=0 || modern<=0 || taps<=0 || channel<=0) return null;
        // Both layouts have a dormant UserSettingItem. Require the same widget, label,
        // tag and closure allocator. Never enable the original developer callback.
        if (dest(b,classic+4)!=dest(b,modern+4) || dest(b,classic+40)!=dest(b,modern+40)
                || b.getInt(classic)!=0x37200700 || b.getInt(modern)!=0x54000621) return null;
        for (int d:new int[]{12,16,76,80}) if (b.getInt(classic+d)!=b.getInt(modern+d)) return null;
        int add=b.getInt(classic+76), load=b.getInt(classic+80);
        if ((add&0xffc003ff)!=0x91400361 || (load&0xffc003ff)!=0xf9400021
                || (b.getInt(channel+68)>>>26)!=37) return null;
        int label=-1;
        byte[] original="DEBUG MODE".getBytes(StandardCharsets.US_ASCII);
        outer: for (int p=1; p<text-original.length; p++) {
            if (b.get(p)!='D' || b.get(p-1)!=(byte)0x94) continue;
            for (int j=1;j<original.length;j++) if (b.get(p+j)!=original[j]) continue outer;
            if (label!=-1) return null;
            label=p;
        }
        if (label<0) return null;
        StringBuilder out=new StringBuilder();
        // Same-size one-byte Dart string. Preserve all serialization boundaries.
        ByteBuffer caption=ByteBuffer.wrap("NQL Tweaks".getBytes(StandardCharsets.US_ASCII)).order(ByteOrder.LITTLE_ENDIAN);
        for (int d=0;d<10;d+=4) {
            int prev=b.getInt(label+d);
            row(out,label+d,prev,d==8 ? (prev&0xffff0000)|(caption.getShort(d)&65535) : caption.getInt(d));
        }
        // The two async onTap closures surround the route builder. Retain InitAsync,
        // the final call PC, its pointer stack map and ReturnAsync. Use the app's
        // platform MethodChannel with the existing row tag as a private method name.
        // No other caller of the platform channel or the route builder is changed.
        for (int base:new int[]{taps,taps+0xe4}) {
            int call=base+0xb8, target=dest(b,channel+68);
            if (dest(b,base+56)!=dest(b,channel+32) || dest(b,call+8)!=dest(b,channel+88)
                    || dest(b,call)!=dest(b,taps+0xb8) || b.getInt(base+8)!=0xd100e1ef
                    || target<0 || target>=b.limit() || Math.abs(target-call)>=0x8000000) return null;
            int[] send={
                0xf81e83b6, // stur x22, [fp, #-24] (tagged null)
                b.getInt(channel+36), b.getInt(channel+40), b.getInt(channel+44),
                (add & ~31)|16, (load & ~1023)|(16<<5)|16,
                0xa90041f6, // stp x22, x16, [dart_sp] (argument, method)
                b.getInt(channel+64), 0x94000000|(((target-call)>>2)&0x3ffffff)
            };
            for (int p=base+60;p<=call;p+=4) {
                int index=(p-call)/4+send.length-1;
                row(out,p,b.getInt(p),index<0 ? 0xd503201f : send[index]);
            }
        }
        for (int gate:new int[]{classic,modern}) row(out,gate,b.getInt(gate),0xd503201f);
        return out.toString();
    }

    public static Map<String,String> discover(File file, String[] patterns, List<Map<String,String>> profiles)
            throws IOException {
        try (FileInputStream in=new FileInputStream(file)) {
            FileChannel channel=in.getChannel();
            if (channel.size()<128 || channel.size()>Integer.MAX_VALUE) throw new IOException("Missing ARM64 split");
            ByteBuffer b=channel.map(FileChannel.MapMode.READ_ONLY,0,channel.size()).order(ByteOrder.LITTLE_ENDIAN);
            List<List<Window>> sets=new ArrayList<>();
            List<Window> all=new ArrayList<>();
            for (String pattern:patterns) {
                List<Window> windows=new ArrayList<>();
                for (String line:pattern.trim().split("\n")) windows.add(new Window(line.trim()));
                sets.add(windows);
                all.addAll(windows);
            }
            int text=scan(b,all);
            Map<String,String> found=new LinkedHashMap<>();
            Set<String> ambiguous=new HashSet<>();
            for (int i=0;i<sets.size();i++) {
                List<Window> windows=sets.get(i);
                Map<String,String> profile=profiles.get(i);
                for (String key:profile.keySet()) {
                    String edits=resolve(b,windows,key,profile.get(key));
                    if (edits==null) continue;
                    String previous=found.put(key,edits);
                    if (previous!=null && !previous.equals(edits)) {
                        // One layout can add a placement to a common tail (camera Get pill).
                        if (previous.endsWith(edits)) found.put(key,previous);
                        else if (!edits.endsWith(previous)) ambiguous.add(key);
                    }
                }
                String menu=settings(b,text,windows);
                if (menu!=null) found.put("SETTINGS",menu);
            }
            for (String key:ambiguous) found.remove(key);
            return found;
        }
    }
}
