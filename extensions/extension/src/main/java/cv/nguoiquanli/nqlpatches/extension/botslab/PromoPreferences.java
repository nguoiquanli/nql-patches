// SPDX-License-Identifier: GPL-3.0-only
package cv.nguoiquanli.nqlpatches.extension.botslab;

import java.util.HashMap;
import java.util.Map;

public final class PromoPreferences {
    private PromoPreferences() {}

    private static boolean isPrompt(String key) {
        if (key == null) return false;
        if (key.startsWith("flutter.")) key = key.substring(8);
        return key.equals("should_show_member_purchase_tips")
            || key.equals("should_show_member_renewal_in_1_days")
            || key.equals("should_show_member_renewal_in_3_days")
            || key.equals("should_show_member_renewal_in_7_days");
    }

    // Legacy Flutter reads a map, while the newer plugin can also request one key.
    // Preserve filtered key sets, immutable maps, non-boolean encodings and persisted values.
    public static Map<String, Object> filter(Map<String, Object> values) {
        if (values == null) return null;
        Map<String, Object> result = values;
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            if (Boolean.TRUE.equals(entry.getValue()) && isPrompt(entry.getKey())) {
                if (result == values) result = new HashMap<>(values);
                result.put(entry.getKey(), false);
            }
        }
        return result;
    }

    public static boolean suppress(String key) {
        return isPrompt(key);
    }
}
