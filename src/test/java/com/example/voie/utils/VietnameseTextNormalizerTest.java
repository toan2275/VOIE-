package com.example.voie.utils;

import com.example.voie.entity.dto.response.OffsetMappingSegment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VietnameseTextNormalizerTest {

    private final VietnameseTextNormalizer normalizer = new VietnameseTextNormalizer();

    @Test
    @DisplayName("BR-2.1: Splits concatenated teencode words, expands dictionary, and preserves dotted phone numbers")
    void splitsConcatenatedTeencodeAndPreservesDottedPhone() {
        String raw = "cho e aophong2c den szL ib gia bn dc 12 nguyen trai hn sdt 0912.345.678";
        VietnameseTextNormalizer.Result res = normalizer.normalize(raw);

        assertThat(res.changed()).isTrue();
        assertThat(res.normalizedText())
                .contains("áo phông")
                .contains("2 cái")
                .contains("size L")
                .contains("inbox")
                .contains("bao nhiêu")
                .contains("địa chỉ")
                .contains("Hà Nội")
                .contains("0912.345.678");

        assertThat(res.offsetMap()).isNotEmpty();
        for (OffsetMappingSegment seg : res.offsetMap()) {
            assertThat(seg.getOrigStart()).isBetween(0, seg.getOrigEnd());
            assertThat(seg.getOrigEnd()).isLessThanOrEqualTo(raw.length());
            assertThat(seg.getNormStart()).isBetween(0, seg.getNormEnd());
            assertThat(seg.getNormEnd()).isLessThanOrEqualTo(res.normalizedText().length());
        }
    }

    @Test
    @DisplayName("BR-2.1: Projects normalized span coordinates back to exact original UTF-16 slice")
    void projectsNormalizedOffsetsBackToOriginal() {
        String raw = "lay 2c den szL sdt 0912.345.678";
        VietnameseTextNormalizer.Result res = normalizer.normalize(raw);

        String norm = res.normalizedText();
        int phoneNormStart = norm.indexOf("0912.345.678");
        assertThat(phoneNormStart).isGreaterThan(0);

        VietnameseTextNormalizer.OriginalSpan projected = normalizer.projectToOriginal(
                raw,
                res.offsetMap(),
                phoneNormStart,
                phoneNormStart + "0912.345.678".length()
        );
        assertThat(raw.substring(projected.start(), projected.end())).isEqualTo("0912.345.678");
    }

    @Test
    @DisplayName("BR-2.1: Preserves disambiguated units like 65kg and 1m70 instead of turning 'kg' into 'khong'")
    void doesNotCorruptUnitsWhenNormalizing() {
        String raw = "cao 1m70 nang 65kg mac szM dc ko shop";
        VietnameseTextNormalizer.Result res = normalizer.normalize(raw);

        assertThat(res.normalizedText())
                .contains("65kg")
                .contains("1m70")
                .contains("size M")
                .contains("được không");
    }
}
