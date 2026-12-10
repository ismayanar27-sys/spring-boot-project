package com.myapp.myapp.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity //Bu sinfin JPA entity-si olduğunu,yəni verilənlər bazasındakı cədvəli təmsil etdiyini bildirir
@Table(name="clients") // Verilənlər bazasındakı cədvəlin adını "clients" olaraq təyin edir
@Getter // yalnız getter metodlarını avtomatik yaradır
@Setter // yalnız setter metodlarını avtomatik yaradır
public class Client {
        @Id // Bu sahənin cədvəlin primary key (əsas açarı) olduğunu bildirir
        @GeneratedValue(strategy = GenerationType.IDENTITY) // ID-nin avtomatik artırılmasını təmin edir
        private  Long id;

        @Column(nullable = false, length = 100)
        private String name; // Müştərinin adı

        //  DTO 1000 simvola icazə verir, default varchar(255) xəta verirdi
        @Column(length = 1000)
        private String description; // Müştəri haqqında qısa təsvir

        //  DTO 1000 simvola icazə verir, default varchar(255) xəta verirdi
        @Column(length = 1000)
        private String information; // Əlavə məlumat

        //  nullable = false və length = 254 (e-poçt standart həddi) əlavə olundu
        @Column(unique = true, nullable = false, length = 254) // Bu sahədəki dəyərlərin təkrarolunmaz olmasını təmin edir
        private String email; // Müştərinin elektron poçt ünvanı
}