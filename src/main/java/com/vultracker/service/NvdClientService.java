package com.vultracker.service;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NvdClientService {

    // This is a stub implementation
    // In a real application, this would integrate with the NVD API
    public List<?> searchByKeyword(String keyword) {
        return List.of(); // Return empty list for now
    }
}
