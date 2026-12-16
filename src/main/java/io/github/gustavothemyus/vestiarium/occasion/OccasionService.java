package io.github.gustavothemyus.vestiarium.occasion;

import io.github.gustavothemyus.vestiarium.shared.Lang;
import io.github.gustavothemyus.vestiarium.catalog.CatalogService;
import io.github.gustavothemyus.vestiarium.catalog.CatalogType;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OccasionService {

    private final OccasionRepository repo;
    private final CatalogService catalog;

    public OccasionService(OccasionRepository repo, CatalogService catalog) {
        this.repo = repo;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public List<OccasionResponse> list(Long userId, boolean includeInactive) {
        return repo.list(userId, includeInactive);
    }

    @Transactional
    public OccasionResponse create(Long userId, OccasionRequest req) {
        List<Long> banned = validateCategories(userId, req);
        Long id;
        try {
            id = repo.insert(userId, req);
        } catch (DuplicateKeyException e) {
            throw duplicated();
        }
        repo.replaceBanned(id, banned);
        return repo.find(userId, id).orElseThrow();
    }

    @Transactional
    public OccasionResponse update(Long userId, Long id, OccasionRequest req) {
        List<Long> banned = validateCategories(userId, req);
        try {
            if (repo.update(userId, id, req) == 0) {
                throw notFoundFemale();
            }
        } catch (DuplicateKeyException e) {
            throw duplicated();
        }
        repo.replaceBanned(id, banned);
        return repo.find(userId, id).orElseThrow();
    }

    /** Deletes for good, as long as no saved look or schedule day uses the occasion (RN-25). */
    @Transactional
    public void remove(Long userId, Long id) {
        repo.find(userId, id).orElseThrow(OccasionService::notFoundFemale);
        long looks = repo.countLooks(id);
        long days = repo.countScheduledDays(id);
        if (looks > 0 || days > 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "OCCASION_IN_USE",
                    Lang.t("Esta ocasião está em {0} e em {1}. Desative-a para parar de usar, ou apague esses looks antes.",
                            Lang.t(looks == 1 ? "{0} look salvo" : "{0} looks salvos", looks),
                            Lang.t(days == 1 ? "{0} dia da agenda" : "{0} dias da agenda", days)), null);
        }
        repo.remove(userId, id);
    }

    /** Disabling removes the occasion from new choices and keeps the history (RN-25). */
    @Transactional
    public OccasionResponse setActive(Long userId, Long id, boolean active) {
        if (repo.setActive(userId, id, active) == 0) {
            throw notFoundFemale();
        }
        return repo.find(userId, id).orElseThrow();
    }

    private List<Long> validateCategories(Long userId, OccasionRequest req) {
        List<Long> ids = req.bannedCategoryIds() == null ? List.of()
                : req.bannedCategoryIds().stream().distinct().toList();
        for (Long c : ids) {
            // a disabled category can stay banned: currentId = c allows that case
            catalog.validateReference(CatalogType.CATEGORY, userId, c, c, "bannedCategoryIds");
        }
        return ids;
    }

    private static BusinessException duplicated() {
        return new BusinessException(HttpStatus.CONFLICT, "OCCASION_DUPLICATE",
                "Já existe uma ocasião com esse nome", "name");
    }

    private static BusinessException notFoundFemale() {
        return new BusinessException(HttpStatus.NOT_FOUND, "OCCASION_NOT_FOUND", "Ocasião não encontrada", null);
    }
}
