package com.dairyfarm.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "payment_screenshots")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentScreenshot {
    @Id private Long paymentId;

    @Column(nullable = false, length = 20)
    private String contentType;

    @Lob
    @Column(nullable = false, length = 2097152)
    private byte[] image;
}
