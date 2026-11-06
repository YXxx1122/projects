package com.hotel_booking.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.*;
import org.hibernate.annotations.NaturalId;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    // 使用 userName 作为自然主键（业务唯一标识），不可更改
    @NaturalId(mutable = false)
    @NotBlank(message = "userName cannot be blank")
    @Column(nullable = false, unique = true)
    private String userName;

    private String firstName;
    private String lastName;

    @NotBlank(message = "email cannot be blank")
    @Column(nullable = false, unique = true)
    private String email;

    @NotBlank(message = "password cannot be blank")
    @Column(nullable = false)
    private String password;
}
