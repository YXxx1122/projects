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
    @Setter(AccessLevel.NONE) // 防止业务代码修改
    private Long id;

    // 用 userName 作为自然主键（业务唯一标识），不可更改
    @NaturalId(mutable = false)
    @NotBlank(message = "userName call not be blank")
    @Column(nullable = false, unique = true)
    private String userName;

    private String firstName;

    private String lastName;

    @NotBlank(message = "email can not be blank")
    @Column(nullable = false, unique = true)
    private String email;

    @NotBlank(message = "password can not be blank")
    @Column(nullable = false)
    private String password;
}
