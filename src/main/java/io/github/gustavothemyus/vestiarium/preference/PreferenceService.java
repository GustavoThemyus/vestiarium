package io.github.gustavothemyus.vestiarium.preference;

import io.github.gustavothemyus.vestiarium.catalog.CatalogRepository;
import io.github.gustavothemyus.vestiarium.catalog.CatalogType;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** RF-32 (mark like or dislike between two colors) and RF-34 (see and delete, including the learned ones). */
@Service
public class PreferenceService {

    private final ColorPreferenceRepository repo;
    private final CatalogRepository catalogs;

    public PreferenceService(ColorPreferenceRepository repo, CatalogRepository catalogs) {
        this.repo = repo;
        this.catalogs = catalogs;
    }

    @Transactional(readOnly = true)
    public PreferencesResponse list(Long userId) {
        return new PreferencesResponse(
                repo.list(userId).stream().map(l -> new PreferencesResponse.Preference(l.id(), l.colorAId(),
                        l.colorBId(), l.verdict(), l.weight(), l.origin())).toList(),
                repo.observations(userId).stream().map(o -> new PreferencesResponse.Observation(o.colorAId(),
                        o.colorBId(), o.weight())).toList());
    }

    @Transactional
    public PreferencesResponse.Preference markAs(Long userId, PreferenceRequest req) {
        if (req.colorAId().equals(req.colorBId())) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "PREFERENCE_SAME_COLOR",
                    "Escolha duas cores diferentes", "colorBId");
        }
        for (Long id : List.of(req.colorAId(), req.colorBId())) {
            if (!catalogs.exists(CatalogType.COLOR, userId, id, false)) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "COLOR_NOT_FOUND", "Cor não encontrada", "colorAId");
            }
        }
        Long id = repo.saveManual(userId, req.colorAId(), req.colorBId(), req.verdict());
        var l = repo.find(userId, id).orElseThrow();
        return new PreferencesResponse.Preference(l.id(), l.colorAId(), l.colorBId(), l.verdict(), l.weight(), l.origin());
    }

    /** Deleting a learned one resets the pair's count, so it does not come back on the next use. */
    @Transactional
    public void removeItem(Long userId, Long id) {
        var l = repo.find(userId, id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                "PREFERENCIA_NAO_ENCONTRADA", "Preferência não encontrada", null));
        repo.removeItem(userId, id);
        if (l.origin() == PreferenceOrigin.APRENDIDA) {
            repo.resetAffinity(userId, l.colorAId(), l.colorBId());
        }
    }
}
