package io.github.gustavothemyus.vestiarium.photo;

/** Where the piece photos are stored. Default: the peca_foto table in Postgres; optional: Supabase Storage. */
public interface PhotoStorage {

    /** Saves the user's image and returns its public URL (with a random, unguessable id). */
    String upload(Long userId, byte[] bytes, String contentType);

    /**
     * Deletes the image from the URL returned by {@link #upload}. A failure here must not break the request.
     */
    void removeItem(String url);
}
