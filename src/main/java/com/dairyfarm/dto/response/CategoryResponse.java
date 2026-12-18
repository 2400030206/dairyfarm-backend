package com.dairyfarm.dto.response;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CategoryResponse {
    private Long categoryId;

    private String categoryName;
}
