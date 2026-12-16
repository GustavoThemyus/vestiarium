package io.github.gustavothemyus.vestiarium;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gustavothemyus.vestiarium.shared.Lang;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class LangTest {

    @AfterEach
    void reset() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void portugueseWithoutARequestLanguage() {
        assertThat(Lang.t("Só cabe uma peça em {0}", "bolsa")).isEqualTo("Só cabe uma peça em bolsa");
    }

    @Test
    void englishWhenAsked() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        assertThat(Lang.t("Só cabe uma peça em {0}", Lang.t("bolsa"))).isEqualTo("Only one piece fits in bag");
        assertThat(Lang.t("Texto que não existe")).isEqualTo("Texto que não existe");
    }
}
