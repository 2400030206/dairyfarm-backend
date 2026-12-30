package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

@Getter
@Setter
public class RazorpayMeReceiptRequest extends RazorpayMeReferenceRequest {
    @Schema(type = "string", format = "binary", description = "Optional JPEG or PNG, up to 2 MB")
    private MultipartFile screenshot;
}
