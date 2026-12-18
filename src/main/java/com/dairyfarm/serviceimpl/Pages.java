package com.dairyfarm.serviceimpl;

import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class Pages {
    private Pages() {}

    public static Pageable of(int page, int size, String id) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException("Page must be nonnegative and size between 1 and 100");
        }
        return PageRequest.of(page, size, Sort.by(id).descending());
    }
}
