package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.edupath.dto.AdminDiagnosticDto;
import ru.edupath.service.AdminDiagnosticService;

import java.util.List;

@RestController
@RequestMapping("/api/admin/diagnostics")
public class AdminDiagnosticController {

    private final AdminDiagnosticService service;

    public AdminDiagnosticController(AdminDiagnosticService service) {
        this.service = service;
    }

    @GetMapping
    public List<AdminDiagnosticDto> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public AdminDiagnosticDto findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminDiagnosticDto create(@RequestBody AdminDiagnosticDto dto) {
        return service.create(dto);
    }

    @PutMapping("/{id}")
    public AdminDiagnosticDto update(
            @PathVariable Long id,
            @RequestBody AdminDiagnosticDto dto
    ) {
        return service.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
