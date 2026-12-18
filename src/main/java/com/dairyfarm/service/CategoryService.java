package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

import java.util.List;

public interface CategoryService {
    List<CategoryResponse> getAllCategories();

    CategoryResponse addCategory(CategoryRequest request);

    CategoryResponse updateCategory(Long id, CategoryRequest request);

    void deleteCategory(Long id);
}
