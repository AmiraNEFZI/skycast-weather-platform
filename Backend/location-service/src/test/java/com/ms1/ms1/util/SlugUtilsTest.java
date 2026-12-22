package com.ms1.ms1.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SlugUtilsTest {

    @Test
    void slugifiesSimpleAndCompoundNames() {
        assertThat(SlugUtils.slugify("Sfax")).isEqualTo("sfax");
        assertThat(SlugUtils.slugify("La Marsa")).isEqualTo("la-marsa");
        assertThat(SlugUtils.slugify("  Tunis  ")).isEqualTo("tunis");
    }

    @Test
    void removesDiacriticsAndPunctuation() {
        assertThat(SlugUtils.slugify("Béja")).isEqualTo("beja");
        assertThat(SlugUtils.slugify("Aïn Draham")).isEqualTo("ain-draham");
        assertThat(SlugUtils.slugify("Saint-Étienne")).isEqualTo("saint-etienne");
    }

    @Test
    void fallsBackToCityWhenNothingIsUsable() {
        assertThat(SlugUtils.slugify("   ")).isEqualTo("city");
        assertThat(SlugUtils.slugify(null)).isEqualTo("city");
        assertThat(SlugUtils.slugify("!!!")).isEqualTo("city");
    }
}
