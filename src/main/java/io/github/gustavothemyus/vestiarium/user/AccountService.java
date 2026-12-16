package io.github.gustavothemyus.vestiarium.user;

import io.github.gustavothemyus.vestiarium.photo.PhotoStorage;
import io.github.gustavothemyus.vestiarium.piece.PieceService;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import io.github.gustavothemyus.vestiarium.user.AccountDtos.AccountResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Data of the account itself: name, password and profile photo. Everything starts from the authenticated user
 * (RNF-06).
 */
@Service
public class AccountService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PhotoStorage photos;

    public AccountService(UserRepository users, PasswordEncoder encoder, PhotoStorage photos) {
        this.users = users;
        this.encoder = encoder;
        this.photos = photos;
    }

    @Transactional(readOnly = true)
    public AccountResponse view(Long userId) {
        return AccountResponse.from(find(userId));
    }

    @Transactional
    public AccountResponse rename(Long userId, String name) {
        User u = find(userId);
        u.rename(name.trim());
        return AccountResponse.from(u);
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User u = find(userId);
        if (u.isPasswordSet() && (currentPassword == null || !encoder.matches(currentPassword, u.getPasswordHash()))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "CURRENT_PASSWORD_WRONG",
                    "A senha atual não confere", "currentPassword");
        }
        u.changePassword(encoder.encode(newPassword));
    }

    /** The app already sends the final square crop (JPEG), so the limit is the same as for pieces. */
    @Transactional
    public AccountResponse setPhoto(Long userId, byte[] bytes) {
        User u = find(userId);
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "PHOTO_INVALID", "Envie a foto", "file");
        }
        if (bytes.length > PieceService.PHOTO_MAX_BYTES) {
            throw new BusinessException(HttpStatus.PAYLOAD_TOO_LARGE, "PHOTO_TOO_LARGE", "A foto passa de 1 MB", "file");
        }
        String type = PieceService.imageType(bytes);
        if (type == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "PHOTO_INVALID",
                    "Use uma imagem JPEG, PNG ou WebP", "file");
        }
        String previous = u.getPhotoUrl();
        u.setPhoto(photos.upload(userId, bytes, type));
        photos.removeItem(previous);
        return AccountResponse.from(u);
    }

    @Transactional
    public AccountResponse removePhoto(Long userId) {
        User u = find(userId);
        String previous = u.getPhotoUrl();
        u.setPhoto(null);
        photos.removeItem(previous);
        return AccountResponse.from(u);
    }

    private User find(Long userId) {
        return users.findById(userId).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                "CONTA_NAO_ENCONTRADA", "Conta não encontrada", null));
    }
}
