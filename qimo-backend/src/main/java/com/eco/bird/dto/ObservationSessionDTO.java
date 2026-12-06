package com.eco.bird.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ObservationSessionDTO {
    private Long id;
    private LocalDate startedAt;
    private String location;
    private String weather;
    private String notes;
    private Integer observationCount;
    private Integer speciesCount;
    private Integer totalQuantity;
    private LocalDateTime createdAt;
}
