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
        check(found.size()==33 && found.containsKey("SETTINGS"));
        boolean compact="".equals(found.get("SUPPORT"));
        check(compact=="".equals(found.get("HOMEBASE")));
        for (Choices c:Choices.ALL) if(c.kind!=Choices.GATE)
            check(found.containsKey(c.id) && (!found.get(c.id).isEmpty() ||
                (compact && (c.id.equals("SUPPORT") || c.id.equals("HOMEBASE")))));
        // Every builder in both original APKs must yield the previously verified edit sequence.
        boolean exact=false;
        for (Map<String,String> profile:profiles) {
            boolean same=true;
            for (String key:profile.keySet()) same &= found.get(key).trim().equals(profile.get(key).trim());
            exact|=same;
        }
        check(compact || exact);
        if (compact && System.getProperty("botslab.test.dir")!=null) {
            for (String name:List.of("ROW_LOOP","ORDERS","OFFERS","BANNERS"))
                Files.writeString(Paths.get(System.getProperty("botslab.test.dir"),name),found.get(name));
        }
        found.values().removeIf(String::isEmpty);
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
            // Turn off each feature independently. Re-enable from its own recipe
            // before testing the next one. Shared blocks belong to the group.
            Map<Long,Integer> patched=new HashMap<>();
            for (long pc:originals.keySet()) {
                image.seek(pc);
                patched.put(pc,image.readInt());
            }
            for (Choices c:Choices.ALL) if (found.containsKey(c.id)) {
                check(Choices.restore(found.keySet(),Set.of(c.id)).equals(List.of(c.id)));
                String recipe=found.get(c.id);
                Choices.undo(image,recipe);
                Map<Long,Integer> touched=new HashMap<>();
                for (String row:recipe.trim().split("\n")) {
                    String[] words=row.split(" ");
                    touched.put(Long.parseLong(words[0],16),Integer.reverseBytes((int)Long.parseLong(words[1],16)));
                }
                for (long pc:originals.keySet()) {
                    image.seek(pc);
                    if (touched.containsKey(pc)) {
                        check(image.readInt()==touched.get(pc));
                        image.seek(pc);
                        image.writeInt(patched.get(pc));
                    } else check(image.readInt()==patched.get(pc));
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
            moved.values().removeIf(String::isEmpty);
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
        check(Choices.restore(ids,Set.of("home_multi_screen_preview")).equals(List.of("home_multi_screen_preview")));
        check(Choices.restore(Set.of("STORE","SINGLE_TAB","hasAilab"),Set.of("STORE")).equals(List.of("STORE","SINGLE_TAB")));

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
