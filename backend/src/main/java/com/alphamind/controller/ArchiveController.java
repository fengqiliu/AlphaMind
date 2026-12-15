package com.alphamind.controller;

import com.alphamind.archive.ArchiveStatusService;
import com.alphamind.model.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 历史存档的积累情况（只读）。 */
@RestController
@RequestMapping("/api/v1/archive")
@RequiredArgsConstructor
public class ArchiveController {

    private final ArchiveStatusService status;

    @GetMapping("/status")
    public ApiResponse<ArchiveStatusService.Status> status() {
        return ApiResponse.success(status.status());
    }
}
