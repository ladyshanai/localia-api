package com.localia.api.table.service;

import com.localia.api.business.entity.Business;
import com.localia.api.table.dto.CreateTablesRequest;
import com.localia.api.table.dto.DiningTableResponse;
import com.localia.api.table.dto.RenameTableRequest;
import com.localia.api.table.entity.DiningTable;
import com.localia.api.table.exception.TableNameTakenException;
import com.localia.api.table.exception.TableNotFoundException;
import com.localia.api.table.repository.DiningTableRepository;
import com.localia.api.team.service.BusinessAccessService;
import com.localia.api.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Mesas de un negocio. Solo las administra un dueño. */
@Service
public class DiningTableService {

    private final DiningTableRepository tableRepository;
    private final BusinessAccessService accessService;

    public DiningTableService(DiningTableRepository tableRepository, BusinessAccessService accessService) {
        this.tableRepository = tableRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public List<DiningTableResponse> getTables(User user, Long businessId) {
        accessService.requireOwner(user, businessId);
        return toResponses(findTables(businessId));
    }

    /** Crea todas las mesas o ninguna. Devuelve la lista completa. */
    @Transactional
    public List<DiningTableResponse> createTables(User user, Long businessId, CreateTablesRequest request) {
        Business business = accessService.requireOwner(user, businessId);
        Set<String> usedNames = findTables(businessId).stream()
                .map(table -> normalize(table.getName()))
                .collect(Collectors.toSet());

        List<DiningTable> tables = request.names().stream()
                .map(String::strip)
                .map(name -> {
                    if (!usedNames.add(normalize(name))) {
                        throw new TableNameTakenException(name);
                    }
                    return new DiningTable(business, name);
                })
                .toList();

        tableRepository.saveAll(tables);
        return toResponses(findTables(businessId));
    }

    @Transactional
    public DiningTableResponse renameTable(User user, Long businessId, Long tableId, RenameTableRequest request) {
        accessService.requireOwner(user, businessId);
        DiningTable table = findTable(businessId, tableId);
        String name = request.name().strip();

        boolean taken = findTables(businessId).stream()
                .anyMatch(other -> !other.getId().equals(tableId)
                        && normalize(other.getName()).equals(normalize(name)));
        if (taken) {
            throw new TableNameTakenException(name);
        }

        table.rename(name);
        return DiningTableResponse.from(table);
    }

    @Transactional
    public DiningTableResponse renewCode(User user, Long businessId, Long tableId) {
        accessService.requireOwner(user, businessId);
        DiningTable table = findTable(businessId, tableId);
        table.renewCode();
        return DiningTableResponse.from(table);
    }

    /** Baja lógica: su QR deja de funcionar, pero la mesa se conserva para los pedidos ya hechos. */
    @Transactional
    public void deleteTable(User user, Long businessId, Long tableId) {
        accessService.requireOwner(user, businessId);
        findTable(businessId, tableId).deactivate();
    }

    private List<DiningTable> findTables(Long businessId) {
        return tableRepository.findAllByBusinessIdAndActiveTrueOrderByIdAsc(businessId);
    }

    private DiningTable findTable(Long businessId, Long tableId) {
        return tableRepository.findByIdAndBusinessIdAndActiveTrue(tableId, businessId)
                .orElseThrow(TableNotFoundException::new);
    }

    private List<DiningTableResponse> toResponses(List<DiningTable> tables) {
        return tables.stream().map(DiningTableResponse::from).toList();
    }

    private String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
