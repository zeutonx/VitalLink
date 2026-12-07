package com.vitallink.api.health;

import com.vitallink.api.account.CurrentUser;

/**
 * The account (and the phone link) behind a linked phone's token ({@code Authorization: Phone <token>}), resolved by
 * WebConfig. Only the {@code /v1/phone} routes take it: uploads and, for the Android app (not the iPhone Shortcut,
 * {@code shortcut}), the food log. It can't read anything else.
 */
public record PhoneCaller(CurrentUser me, java.util.UUID linkId, boolean shortcut) {

    /** The account, for the Android app's food log; 403 for an iPhone Shortcut key. */
    public CurrentUser foodLog() {
        if (shortcut) {
            throw new com.vitallink.api.core.ApiError(
                    403, "forbidden", "The iPhone Shortcut key can only send readings. Log food on the website.");
        }
        return me;
    }
}
