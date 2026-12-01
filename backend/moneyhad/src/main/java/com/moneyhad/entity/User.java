package com.moneyhad.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.util.List;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Column(unique = true)
    private String email;

    private String password;

    private Double monthlyIncome;

    private String riskAppetite;

    private String financialGoal;

    private boolean verified;

    private String otp;

    @Column(name = "token_version")
    private Integer tokenVersion = 0;

    @JsonIgnore
    @OneToMany(mappedBy = "user")
    private List<Expense> expenses;

    public int getSafeTokenVersion() {
        return tokenVersion != null ? tokenVersion : 0;
    }
}
