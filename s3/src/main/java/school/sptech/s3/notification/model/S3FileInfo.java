package school.sptech.s3.notification.model;

/**
 * AGREGAÇÃO: representa um arquivo do S3. Existe independentemente de qualquer
 * notificação; a UploadNotification apenas o referencia.
 */
public class S3FileInfo {
    private final String bucket;
    private final String key;
    private final String fileName;
    private final long sizeInBytes;

    public S3FileInfo(String bucket, String key, String fileName, long sizeInBytes) {
        this.bucket = bucket;
        this.key = key;
        this.fileName = fileName;
        this.sizeInBytes = sizeInBytes;
    }

    public String getBucket() { return bucket; }
    public String getKey() { return key; }
    public String getFileName() { return fileName; }
    public long getSizeInBytes() { return sizeInBytes; }
}
