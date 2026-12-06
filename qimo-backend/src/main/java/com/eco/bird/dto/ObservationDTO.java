package com.eco.bird.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ObservationDTO {
    private Long id;
    private Long sessionId;
    private Integer speciesId;
    private String speciesSlug;
    private String birdName;
    private LocalDate observedAt;
    private String location;
    private Integer quantity;
    private String note;
    private String photoUrl;
    private LocalDateTime createdAt;
}
