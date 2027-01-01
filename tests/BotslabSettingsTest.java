// SPDX-License-Identifier: GPL-3.0-only
package cv.nguoiquanli.nqlpatches.extension.botslab;

import cv.nguoiquanli.nqlpatches.patches.botslab.BotslabResolver;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public final class BotslabSettingsTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    private static void verify(String path, String[] patterns, List<Map<String,String>> profiles) throws Exception {
        File file=new File(path);
        Map<String,String> found=BotslabResolver.discover(file,patterns,profiles);
        check(found.size()==22 && found.containsKey("SETTINGS"));
        // Every builder in both original APKs must yield the previously verified edit sequence.
        boolean exact=false;
        for (Map<String,String> profile:profiles) {
            boolean same=true;
            for (String key:profile.keySet()) same &= found.get(key).trim().equals(profile.get(key).trim());
            exact|=same;
        }
        check(exact);
        try (RandomAccessFile image=new RandomAccessFile(file,"rw")) {
            Map<Long,Integer> originals=new HashMap<>();
            for (Map.Entry<String,String> entry:found.entrySet()) {
                if (entry.getKey().equals("SETTINGS")) continue;
                for (String line:entry.getValue().trim().split("\n")) {
                    String[] parts=line.split(" ");
                    long pc=Long.parseLong(parts[0],16);
                    image.seek(pc);
                    int before=image.readInt();
                    check(Integer.reverseBytes(before)==(int)Long.parseLong(parts[1],16));
                    originals.putIfAbsent(pc,before);
                    image.seek(pc);
                    image.writeInt(Integer.reverseBytes((int)Long.parseLong(parts[2],16)));
                }
            }
            for (String key:Choices.restore(found.keySet(),found.keySet())) Choices.undo(image,found.get(key));
            for (Map.Entry<Long,Integer> entry:originals.entrySet()) {
                image.seek(entry.getKey());
                check(image.readInt()==entry.getValue());
            }
            try {
                Choices.undo(image,found.get("STORE"));
                throw new AssertionError("Accepted stale image");
            } catch (IOException expected) {}
            // Change the build ID, length and every executable file offset independently of version.
            int distance=65536;
            int ph=64+2*56;
            image.seek(ph+8);
            long from=Long.reverseBytes(image.readLong());
            image.seek(ph+32);
            long bytes=Long.reverseBytes(image.readLong());
            byte[] buffer=new byte[distance];
            while (bytes>0) {
                int n=(int)Math.min(bytes,buffer.length);
                bytes-=n;
                image.seek(from+bytes); image.readFully(buffer,0,n);
                image.seek(from+bytes+distance); image.write(buffer,0,n);
            }
            image.seek(ph+8); image.writeLong(Long.reverseBytes(from+distance));
            image.seek(0x1d8); image.write(new byte[16]);
            Map<String,String> moved=BotslabResolver.discover(file,patterns,profiles);
            check(moved.keySet().equals(found.keySet()));
            for (String key:found.keySet()) {
                String[] lines=found.get(key).trim().split("\n"), actual=moved.get(key).trim().split("\n");
                check(actual.length==lines.length);
                for (int i=0;i<lines.length;i++) {
                    int pc=Integer.parseInt(lines[i].split(" ")[0],16);
                    check(actual[i].equals(Integer.toHexString(pc+(pc<from?0:distance))+lines[i].substring(lines[i].indexOf(' '))));
                }
            }
            image.seek(Integer.parseInt(moved.get("SHIELD").split(" ")[0],16));
            image.writeInt(0);
            Map<String,String> damaged=BotslabResolver.discover(file,patterns,profiles);
            check(!damaged.containsKey("SHIELD") && damaged.containsKey("STORE") && damaged.containsKey("SETTINGS"));
        }
        System.out.println("Verified UI recipes, rollback, relocated image and isolated mismatch: "+path);
    }
    public static void main(String[] args) throws Exception {
        Set<String> ids=new HashSet<>();
        for (Choices c:Choices.ALL) check(ids.add(c.id));
        check(ids.size()==33);
        ids.add("SINGLE_TAB"); ids.add("ROW_LOOP");
        check(!Choices.restore(ids,Set.of("STORE")).contains("SINGLE_TAB"));
        check(Choices.restore(ids,Set.of("ORDERS")).equals(List.of("ORDERS")));
        check(Choices.restore(ids,Set.of("ORDERS","OFFERS")).equals(List.of("ORDERS","OFFERS","ROW_LOOP")));
        check(Choices.restore(Set.of("OFFERS","ROW_LOOP"),Set.of("OFFERS")).equals(List.of("OFFERS","ROW_LOOP")));
        check(Choices.restore(Set.of("STORE","SINGLE_TAB"),Set.of("STORE")).equals(List.of("STORE","SINGLE_TAB")));
        check(Choices.restore(ids,Collections.emptySet()).isEmpty());
        String yaml="a:\n  key: false\nb:\n  key: false\n  second: false\n";
        check(Choices.restoreYaml(yaml,"b\n  key: true\n  second: true").equals("a:\n  key: false\nb:\n  key: true\n  second: true\n"));

        String text=Files.readString(Paths.get("patches/src/main/kotlin/cv/nguoiquanli/nqlpatches/patches/botslab/BotslabUi.kt"));
        List<Map<String,String>> profiles=new ArrayList<>();
        String[] patterns=new String[2];
        for (String id:new String[]{"232","300"}) {
            patterns[profiles.size()]=text.split("private val windows"+id+" = \"\"\"")[1].split("\"\"\"")[0];
            String table=text.split("private val v"+id+" = mapOf")[1].split("\n    \\)")[0];
            Matcher m=Pattern.compile("\"(\\w+)\" to \"\"\"(.*?)\"\"\"",Pattern.DOTALL).matcher(table);
            Map<String,String> profile=new LinkedHashMap<>();
            while (m.find()) profile.put(m.group(1),m.group(2).replaceAll("(?m)^ +",""));
            check(profile.size()==21 && ids.containsAll(profile.keySet()));
            profiles.add(profile);
        }
        for (String path:args) {
            // The mutation tests only ever touch a disposable copy.
            Path copy=Files.createTempFile("botslab-test-", ".bin");
            try {
                Files.copy(Paths.get(path),copy,StandardCopyOption.REPLACE_EXISTING);
                verify(copy.toString(),patterns,profiles);
            } finally { Files.deleteIfExists(copy); }
        }
        System.out.println("Botslab choices OK");
    }
}
