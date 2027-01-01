// SPDX-License-Identifier: GPL-3.0-only
package cv.nguoiquanli.nqlpatches.extension.botslab;

import java.io.*;
import java.util.*;

/** IDs are internal patch keys, never filenames or addresses supplied by preferences. */
final class Choices {
    static final String[][] GROUPS = {
        {"Điều hướng", "Navigation"},
        {"Thanh công cụ", "Toolbar"},
        {"Menu bên", "Side menu"},
        {"Đề xuất dịch vụ", "Subscriptions and services"},
        {"Quảng cáo", "Advertising"},
        {"Quyền riêng tư", "Privacy"}
    };
    static final List<Choices> ALL=new ArrayList<>();
    static final int UI=0, CONFIG=1, GATE=2;
    final String id, vi, en;
    final int group, kind;
    private Choices(int group, int kind, String id, String vi, String en) {
        this.group=group; this.kind=kind; this.id=id; this.vi=vi; this.en=en;
        ALL.add(this);
    }
    static {
        new Choices(0,UI,"STORE","Ẩn Cửa hàng","Hide Store");
        new Choices(0,UI,"SUPPORT","Ẩn Hỗ trợ","Hide Support");
        new Choices(0,UI,"ACTIVITY","Ẩn Hoạt động","Hide Activity");
        new Choices(0,UI,"SECURE_TAB","Ẩn thẻ Secure+","Hide Secure+ tab");
        new Choices(0,UI,"INTELLIGENCE","Ẩn Cloud Intelligence","Hide Cloud Intelligence");
        new Choices(0,CONFIG,"hasAilab","Ẩn AI Lab","Hide AI Lab");
        new Choices(1,UI,"SHIELD","Ẩn biểu tượng BotslabSecure+","Hide BotslabSecure+ icon");
        new Choices(1,UI,"INBOX","Ẩn Trung tâm tin nhắn","Hide Message Center");
        new Choices(1,CONFIG,"home_feedback_button","Ẩn Phản hồi","Hide Feedback");
        new Choices(1,CONFIG,"home_multi_screen_preview","Ẩn chế độ xem nhiều camera","Hide multi-camera preview");
        new Choices(1,CONFIG,"home_small_view","Ẩn chế độ xem thu gọn","Hide compact view");
        new Choices(1,CONFIG,"home_add_scene","Ẩn Thêm ngữ cảnh","Hide Add scene");
        new Choices(2,UI,"BANNERS","Ẩn banner nâng cấp Secure+","Hide Secure+ upgrade banners");
        new Choices(2,UI,"ORDERS","Ẩn Đơn hàng của tôi","Hide My orders");
        new Choices(2,UI,"OFFERS","Ẩn Ưu đãi","Hide Offers");
        new Choices(2,CONFIG,"my_order","Ẩn đơn hàng ở hồ sơ cũ","Hide orders in classic profile");
        new Choices(3,UI,"REMINDERS","Ẩn lời mời mua và gia hạn gói","Hide purchase and renewal reminders");
        new Choices(3,UI,"HOMEBASE","Ẩn đề xuất sao lưu HomeBase","Hide HomeBase backup offers");
        new Choices(3,UI,"CAMERA","Ẩn đề xuất lưu trữ của camera","Hide camera cloud offers");
        new Choices(3,UI,"DOORBELL","Ẩn đề xuất lưu trữ của chuông cửa","Hide doorbell cloud offers");
        new Choices(3,UI,"PROFILE_BANNERS","Ẩn banner trong hồ sơ cũ","Hide classic profile banners");
        new Choices(3,CONFIG,"camera_device_abroad_insurance","Ẩn bảo hành mở rộng","Hide extended warranty");
        new Choices(3,CONFIG,"common_aiskills_service","Ẩn dịch vụ AI","Hide AI services");
        new Choices(3,CONFIG,"AI_STORE","Ẩn cửa hàng AI của thiết bị","Hide device AI store");
        new Choices(4,UI,"HOME_ADS","Ẩn banner trang chủ","Hide Home banners");
        new Choices(4,UI,"LIVE_BANNERS","Ẩn quảng cáo khi xem trực tiếp","Hide live view banners");
        new Choices(4,UI,"FLOATING","Ẩn quảng cáo nổi","Hide floating ads");
        new Choices(4,UI,"RECORDER","Ẩn quảng cáo trên đầu ghi","Hide recorder ads");
        new Choices(4,CONFIG,"ad_fold_banner","Ẩn quảng cáo trong hồ sơ","Hide profile ads");
        new Choices(4,CONFIG,"app_amazon_config","Tắt lời mời đánh giá","Disable review requests");
        new Choices(4,GATE,"INLINE","Ẩn quảng cáo trong nội dung","Hide inline ads");
        new Choices(4,GATE,"INTERSTITIAL","Ẩn quảng cáo xen kẽ","Hide interstitial ads");
        new Choices(5,GATE,"REPORTS","Tắt báo cáo sử dụng Qihoo","Disable Qihoo usage reporting");
    }

    static List<String> restore(Set<String> installed, Set<String> disabled) {
        boolean nav=false, drawer=false, activeNav=false, activeDrawer=false;
        List<String> result=new ArrayList<>();
        for (Choices c:ALL) if (c.kind==UI && installed.contains(c.id)) {
            boolean off=disabled.contains(c.id);
            if (off) result.add(c.id);
            if (c.group==0) { nav=true; activeNav|=!off; }
            if (c.id.equals("ORDERS") || c.id.equals("OFFERS")) {
                drawer=true; activeDrawer|=!off;
            }
        }
        // Restore optional branches before restoring their shared instruction block.
        if (drawer && !activeDrawer && installed.contains("ROW_LOOP")) result.add("ROW_LOOP");
        if (nav && !activeNav && installed.contains("SINGLE_TAB")) result.add("SINGLE_TAB");
        return result;
    }

    static void undo(RandomAccessFile image, String recipe) throws IOException {
        for (String line:recipe.trim().split("\n")) {
            String[] f=line.split(" ");
            if (f.length!=3) throw new IOException("Malformed setting");
            long pc=Long.parseLong(f[0],16);
            if ((pc&3)!=0 || pc<0 || pc>image.length()-4) throw new IOException("Invalid setting");
            image.seek(pc);
            if (Integer.reverseBytes(image.readInt())!=(int)Long.parseLong(f[2],16))
                throw new IOException("Stale Botslab image");
            image.seek(pc);
            image.writeInt(Integer.reverseBytes((int)Long.parseLong(f[1],16)));
        }
    }

    static String restoreYaml(String yaml,String original) throws IOException {
        String[] saved=original.split("\n"), lines=yaml.split("\n",-1);
        int restored=0;
        boolean active=false;
        for (int i=0;i<lines.length;i++) {
            String line=lines[i].trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (!Character.isWhitespace(lines[i].charAt(0))) {
                active=line.startsWith(saved[0]+":");
                continue;
            }
            if (active) for (int j=1;j<saved.length;j++) {
                String key=saved[j].trim().split(":",2)[0].trim();
                if (line.split(":",2)[0].trim().equals(key)) {
                    lines[i]=saved[j]+(lines[i].endsWith("\r")?"\r":"");
                    restored++;
                }
            }
        }
        if (restored!=saved.length-1) throw new IOException("Ambiguous setting");
        return String.join("\n",lines);
    }
}
