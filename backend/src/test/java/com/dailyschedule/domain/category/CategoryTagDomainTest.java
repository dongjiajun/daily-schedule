package com.dailyschedule.domain.category;

import com.dailyschedule.domain.tag.Tag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CategoryTagDomainTest {

    @Test
    @DisplayName("Category.isValid → 名称非空校验")
    void categoryValidation() {
        Category valid = new Category("工作", "#3b82f6");
        valid.setUserId(1L);
        assertThat(valid.isValid()).isTrue();
        assertThat(valid.getName()).isEqualTo("工作");
        assertThat(valid.getColor()).isEqualTo("#3b82f6");

        Category blank = new Category("  ", "#000");
        assertThat(blank.isValid()).isFalse();
        assertThat(new Category().isValid()).isFalse();
    }

    @Test
    @DisplayName("Tag.isValid → 名称非空校验")
    void tagValidation() {
        Tag valid = new Tag("紧急", "#ef4444");
        valid.setUserId(1L);
        assertThat(valid.isValid()).isTrue();
        assertThat(valid.getName()).isEqualTo("紧急");
        assertThat(valid.getColor()).isEqualTo("#ef4444");

        Tag blank = new Tag("", "#000");
        assertThat(blank.isValid()).isFalse();
        assertThat(new Tag().isValid()).isFalse();
    }
}
