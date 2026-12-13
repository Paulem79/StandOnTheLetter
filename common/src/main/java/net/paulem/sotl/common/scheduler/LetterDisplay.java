package net.paulem.sotl.common.scheduler;

import net.paulem.sotl.common.SOTLConfig;
import net.paulem.sotl.common.SOTLSettings;
import net.paulem.sotl.common.language.Messages;

/** What the players are told alongside a letter. */
public enum LetterDisplay {
    SPINNING,
    FINAL;

    public String subtitle(String locale) {
        SOTLConfig config = SOTLSettings.config();
        return switch (this) {
            case SPINNING -> Messages.SPINNING.translate(config.spinningText(), locale);
            case FINAL -> Messages.FINAL.translate(config.finalText(), locale)
                    .replace(SOTLConfig.SECONDS_PLACEHOLDER, String.valueOf(config.destructionDelaySeconds()));
        };
    }
}
