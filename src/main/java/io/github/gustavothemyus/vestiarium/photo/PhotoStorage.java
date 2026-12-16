package io.github.gustavothemyus.vestiarium.photo;

/** Onde as fotos das pecas ficam guardadas. Padrao: tabela peca_foto no Postgres; opcional: Supabase Storage. */
public interface PhotoStorage {

    /** Grava a imagem do usuario e devolve a URL publica dela (com id aleatorio, nao adivinhavel). */
    String upload(Long userId, byte[] bytes, String contentType);

    /** Apaga a imagem a partir da URL devolvida por {@link #enviar}. Falhar aqui nao pode derrubar o pedido. */
    void removeItem(String url);
}
