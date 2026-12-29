package com.restaurant.management.service;

import com.restaurant.management.dto.CategoryDto;
import com.restaurant.management.entity.MenuItem;
import com.restaurant.management.exception.BadRequestException;
import com.restaurant.management.repository.CategoryRepository;
import com.restaurant.management.repository.MenuItemRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class CategoryServiceTest {

    @Autowired private CategoryService categoryService;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private MenuItemRepository menuItemRepository;
    @Autowired private EntityManager entityManager;

    @Test
    @DisplayName("Danh mục còn món thì không xóa được, món chưa bán vẫn còn nguyên")
    void categoryWithDishesCannotBeDeleted() {
        Long id = create("Món Thử");
        addDish(id);
        addDish(id);
        long dishes = menuItemRepository.count();
        // Reload from the database: in memory the category still has an empty dish list and nothing would cascade
        entityManager.flush();
        entityManager.clear();

        assertThatThrownBy(() -> {
            categoryService.deleteCategory(id);
            entityManager.flush();
        }).isInstanceOf(BadRequestException.class).hasMessageContaining("còn 2 món");
        assertThat(menuItemRepository.count()).isEqualTo(dishes);
        assertThat(categoryRepository.existsById(id)).isTrue();
    }

    @Test
    @DisplayName("Danh mục trống xóa được, không ảnh hưởng món nào")
    void emptyCategoryCanBeDeleted() {
        Long id = create("Món Thử");
        long dishes = menuItemRepository.count();

        categoryService.deleteCategory(id);
        entityManager.flush();

        assertThat(categoryRepository.existsById(id)).isFalse();
        assertThat(menuItemRepository.count()).isEqualTo(dishes);
    }

    @Test
    @DisplayName("Tên trùng khác hoa thường hoặc khoảng trắng vẫn là trùng, cả khi tạo và khi đổi tên")
    void duplicateNameIsRejected() {
        create("Bánh Thử");
        Long other = create("Kem Thử");

        assertThatThrownBy(() -> create(" bánh thử ")).isInstanceOf(BadRequestException.class).hasMessageContaining("đã có");
        assertThatThrownBy(() -> categoryService.updateCategory(other, named("BÁNH THỬ")))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("đã có");
    }

    @Test
    @DisplayName("Đổi hoa thường của chính tên mình thì được, tên được cắt khoảng trắng")
    void renamingToItsOwnNameIsAllowed() {
        Long id = create("bánh thử");
        assertThat(categoryService.updateCategory(id, named(" Bánh Thử ")).getName()).isEqualTo("Bánh Thử");
    }

    private Long create(String name) {
        return categoryService.createCategory(named(name)).getId();
    }

    private CategoryDto named(String name) {
        return CategoryDto.builder().name(name).build();
    }

    private void addDish(Long categoryId) {
        menuItemRepository.save(MenuItem.builder().name("Món chưa bán").price(BigDecimal.TEN).isAvailable(true)
                .category(categoryRepository.findById(categoryId).orElseThrow()).build());
    }
}
