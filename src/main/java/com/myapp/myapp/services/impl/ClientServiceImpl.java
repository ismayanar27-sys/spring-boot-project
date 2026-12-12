package com.myapp.myapp.services.impl;

import com.myapp.myapp.dtos.ClientDtos.ClientCreateDto;
import com.myapp.myapp.dtos.ClientDtos.ClientDto;
import com.myapp.myapp.dtos.ClientDtos.ClientUpDateDto;
import com.myapp.myapp.models.Client;
import com.myapp.myapp.repositories.ClientRepository;
import com.myapp.myapp.services.ClientService;
import jakarta.persistence.EntityNotFoundException; //controller bu xətanı tutur
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service // Bu annotasiya Spring'ə bu sinfin biznes məntiqi daşıyan bir xidmət sinfi olduğunu bildirir.
public class ClientServiceImpl implements ClientService {
    private final ClientRepository clientRepository;
    private final ModelMapper modelMapper;

    // Konstruktor: Spring avtomatik olaraq bu obyektləri daxil edir (Dependency Injection).
    public ClientServiceImpl(ClientRepository clientRepository, ModelMapper modelMapper) {
        this.clientRepository = clientRepository;
        this.modelMapper = modelMapper;
    }

    @Override
    public List<ClientDto> getAllClients() {
        // Bütün müştəriləri verilənlər bazasından gətirir.
        List<Client> clients = clientRepository.findAll();
        // Gətirilən Client obyektlərini ClientDto obyektlərinə çevirir.
        List<ClientDto> clientDtos = clients.stream().map(x -> modelMapper.map(x, ClientDto.class)).toList();
        return clientDtos;
    }

    @Override
    public ClientDto getClientsId(Long id) {
        // ID-yə görə müştərini tapır. Tapmasa mənalı mesajla xəta atır. ( mesaj)
        // ClientController EntityNotFoundException tutur, RuntimeException isə 500 verirdi.
        Client client = clientRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Müştəri tapılmadı, ID: " + id));
        // Tapılan Client obyektini ClientDto obyektinə çevirir.
        return modelMapper.map(client, ClientDto.class);
    }

    @Override
    public boolean createClients(ClientCreateDto clientCreateDto) {
        // e-poçt böyük/kiçik hərfdən asılı olmayaraq təkrar yoxlanılır.
        // Controller IllegalArgumentException-u tutub formada mesaj göstərir.
        String email = clientCreateDto.getEmail().trim();
        if (clientRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Bu e-poçt ünvanı ilə müştəri artıq mövcuddur.");
        }
        clientCreateDto.setEmail(email);

        // Yeni ClientCreateDto obyektini Client obyektinə çevirir.
        Client client = modelMapper.map(clientCreateDto, Client.class);
        // Yeni müştəri məlumatını verilənlər bazasına yadda saxlayır.
        clientRepository.save(client);
        return true;
    }

    @Override
    public boolean updateClients(ClientUpDateDto clientUpDateDto, Long id) {
        // Yenilənəcək müştərinin ID-sini tapır.
        Optional<Client> optionalClient = clientRepository.findById(id);
        // Əgər müştəri tapılıbsa, məlumatları yeniləyir.
        if (optionalClient.isPresent()) {
            // başqa müştəridə eyni e-poçt varsa xəta atılır (özü istisna).
            String email = clientUpDateDto.getEmail().trim();
            if (clientRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
                throw new IllegalArgumentException("Bu e-poçt ünvanı ilə müştəri artıq mövcuddur.");
            }
            clientUpDateDto.setEmail(email);

            Client client = optionalClient.get();
            // ClientUpDateDto obyektinin məlumatlarını mövcud Client obyektinə köçürür.
            modelMapper.map(clientUpDateDto, client);
            // id həmişə URL-dəki id olaraq qalır (DTO-dan dəyişdirilə bilməsin).
            client.setId(id);
            // Yenilənmiş məlumatı verilənlər bazasına yadda saxlayır.
            clientRepository.save(client);
            return true;
        }
        return false;
    }

    @Override
    public boolean deleteClients(Long id) {
        //Silməzdən əvvəl ID-nin mövcudluğunu yoxlayırıq.
        if (clientRepository.existsById(id)) {
            clientRepository.deleteById(id);
            return true; // Uğurlu silinmə
        }
        return false; // Müştəri tapılmadı
    }

    @Override
    public ClientUpDateDto findClientById(Long id) {
        // ID-yə görə müştərini tapır və yeniləmə forması üçün DTO-ya çevirir.
        // EntityNotFoundException (controller-dəki catch ilə uyğun).
        Client client = clientRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Müştəri tapılmadı, ID: " + id));
        return modelMapper.map(client, ClientUpDateDto.class);
    }

    //Axtarış metodu.
    @Override
    public List<ClientDto> searchClients(String keyword) {
        // Boşluqları silir. Kiçik hərfə çevirmə lazım deyil, repository metodu artıq IgnoreCase-dir.
        // toLowerCase() default locale-dan asılıdır (az/tr: "I" → "ı") və artıqdır.
        String trimmedKeyword = keyword.trim();

        List<Client> clients = clientRepository.findByNameContainingIgnoreCaseOrEmailContainingIgnoreCaseOrDescriptionContainingIgnoreCase(trimmedKeyword, trimmedKeyword, trimmedKeyword);

        // Axtarış nəticəsində tapılan Client obyektlərini ClientDto siyahısına çevirir.
        List<ClientDto> clientDtos = clients.stream()
                .map(client -> modelMapper.map(client, ClientDto.class))
                .collect(Collectors.toList());

        return clientDtos;
    }

    //Müştərilərin ümumi sayını gətirir (Dynamic Clients Counter üçün)
    @Override
    public long countClients() {
        // ClientRepository interfeysində avtomatik olaraq təmin olunan count() metodunu çağırır.
        return clientRepository.count();
    }
}