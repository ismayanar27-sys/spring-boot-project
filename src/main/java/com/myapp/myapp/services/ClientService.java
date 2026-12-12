package com.myapp.myapp.services;

import com.myapp.myapp.dtos.ClientDtos.ClientCreateDto;
import com.myapp.myapp.dtos.ClientDtos.ClientDto;
import com.myapp.myapp.dtos.ClientDtos.ClientUpDateDto;
import java.util.List;

// Bu interface müştərilərlə bağlı biznes məntiqinin müqaviləsini təyin edir.
// "ClientServiceImpl" sinfi bu interface'i implement edir.
public interface ClientService {
    // Verilənlər bazasından bütün müştəriləri gətirir və ClientDto siyahısı şəklində qaytarır.
    List<ClientDto> getAllClients();

    // ID-yə görə müştərini tapır və ClientDto obyektini qaytarır.
    // müştəri tapılmasa jakarta.persistence.EntityNotFoundException atır.
    ClientDto getClientsId(Long id);

    // Yeni müştəri əlavə edir. Uğurlu olarsa true qaytarır.
    //  e-poçt artıq mövcuddursa IllegalArgumentException atır (controller formada mesaj göstərir).
    boolean createClients(ClientCreateDto clientCreateDto);

    // Müştəri məlumatlarını yeniləyir. Müştəri tapılmasa false qaytarır.
    // e-poçt başqa müştəridə mövcuddursa IllegalArgumentException atır.
    boolean updateClients(ClientUpDateDto clientUpDateDto, Long id);

    // ID-yə görə müştərini silir. Müştəri tapılmasa false qaytarır.
    boolean deleteClients(Long id);

    // ID-yə görə müştərini tapır və ClientUpDateDto obyektini qaytarır.
    // müştəri tapılmasa jakarta.persistence.EntityNotFoundException atır.
    ClientUpDateDto findClientById(Long id);

    //axtarış metodu (ad, e-poçt və təsvirə görə, böyük/kiçik hərfə həssas deyil)
    List<ClientDto> searchClients(String keyword);

    // Müştərilərin ümumi sayını gətirir
    long countClients();
}