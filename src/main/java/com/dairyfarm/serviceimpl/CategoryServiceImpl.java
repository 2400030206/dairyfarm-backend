package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class CategoryServiceImpl implements CategoryService {
    @Autowired private CategoryRepository categories;

    @Override
    public List<CategoryResponse> getAllCategories() {
        List<CategoryResponse> result = new ArrayList<>();
        for (Category c : categories.findAll()) result.add(response(c));
        return result;
    }

    @Override
    public CategoryResponse addCategory(CategoryRequest request) {
        return response(categories.save(new Category(null, request.getCategoryName().trim())));
    }

    @Override
    public CategoryResponse updateCategory(Long id, CategoryRequest request) {
        Category category =
                categories
                        .findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Category"));
        category.setCategoryName(request.getCategoryName().trim());
        return response(category);
    }

    @Override
    public void deleteCategory(Long id) {
        Category category =
                categories
                        .findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Category"));
        categories.delete(category);
    }

    private CategoryResponse response(Category category) {
        return new CategoryResponse(category.getCategoryId(), category.getCategoryName());
    }
}
