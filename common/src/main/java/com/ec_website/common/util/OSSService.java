package com.ec_website.common.util;

import com.amazonaws.HttpMethod;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.GeneratePresignedUrlRequest;
import com.ec_website.common.config.AwsS3Config;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.URL;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * OSS Service for generating upload credentials
 * Supports frontend direct upload mode
 * Uses AWS S3 for file storage
 */
@Service
@Slf4j
public class OSSService {
    
    @Resource
    private AmazonS3 amazonS3Client;
    
    @Resource
    private AwsS3Config awsS3Config;

    /**
     * Generate pre-signed URL for frontend direct upload
     * Uses default expiration time from configuration
     * 
     * @return Map containing upload credentials and pre-signed URL
     */
    public Map<String, String> generateUploadCredential() {
        return generateUploadCredential(awsS3Config.getDefaultExpirationMinutes());
    }
    
    /**
     * Generate upload credential with custom expiration time
     * 
     * @param expirationMinutes Expiration time in minutes
     * @return Map containing upload credentials
     */
    public Map<String, String> generateUploadCredential(int expirationMinutes) {
        return generateUploadCredential(expirationMinutes, null);
    }
    
    /**
     * Generate upload credential with custom expiration and file key
     * 
     * @param expirationMinutes Expiration time in minutes
     * @param fileKey Custom file key/path (optional, will generate UUID if null)
     * @return Map containing upload credentials
     */
    public Map<String, String> generateUploadCredential(int expirationMinutes, String fileKey) {
        try {
            // Generate unique file key if not provided
            if (fileKey == null || fileKey.trim().isEmpty()) {
                fileKey = generateFileKey();
            }
            
            // Calculate expiration date
            Date expiration = new Date(System.currentTimeMillis() + expirationMinutes * 60000L);
            
            // Create pre-signed URL request for PUT operation
            GeneratePresignedUrlRequest request = new GeneratePresignedUrlRequest(
                    awsS3Config.getBucketName(),
                    fileKey,
                    HttpMethod.PUT
            );
            request.setExpiration(expiration);
            
            // Add content type restriction (optional)
            // request.addRequestParameter("Content-Type", "application/octet-stream");
            
            // Generate pre-signed URL
            URL presignedUrl = amazonS3Client.generatePresignedUrl(request);
            
            // Build response credentials
            Map<String, String> credentials = new HashMap<>();
            credentials.put("uploadUrl", presignedUrl.toString());
            credentials.put("fileKey", fileKey);
            credentials.put("bucket", awsS3Config.getBucketName());
            credentials.put("region", awsS3Config.getRegion());
            credentials.put("expireTime", String.valueOf(expiration.getTime()));
            credentials.put("expirationMinutes", String.valueOf(expirationMinutes));
            credentials.put("maxFileSizeMb", String.valueOf(awsS3Config.getMaxFileSizeMb()));
            credentials.put("uploadMethod", "PUT");
            
            // Add full file URL (for accessing after upload)
            String fileUrl = generateFileUrl(fileKey);
            credentials.put("fileUrl", fileUrl);
            
            log.info("Generated S3 upload credential for file: {}, expires in {} minutes", fileKey, expirationMinutes);
            
            return credentials;
            
        } catch (Exception e) {
            log.error("Failed to generate S3 upload credential: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to generate upload credential: " + e.getMessage(), e);
        }
    }
    
    /**
     * Generate upload credential for POST form upload (alternative method)
     * This method provides fields for HTML form upload
     * 
     * @param expirationMinutes Expiration time in minutes
     * @return Map containing form fields for POST upload
     */
    public Map<String, String> generatePostUploadCredential(int expirationMinutes) {
        try {
            String fileKey = generateFileKey();
            Date expiration = new Date(System.currentTimeMillis() + expirationMinutes * 60000L);
            
            // For POST upload, we provide the upload endpoint and necessary form fields
            Map<String, String> credentials = new HashMap<>();
            
            // Upload endpoint
            String endpoint = getS3Endpoint();
            credentials.put("uploadUrl", endpoint + "/" + awsS3Config.getBucketName());
            credentials.put("fileKey", fileKey);
            credentials.put("bucket", awsS3Config.getBucketName());
            credentials.put("region", awsS3Config.getRegion());
            credentials.put("expireTime", String.valueOf(expiration.getTime()));
            credentials.put("uploadMethod", "POST");
            
            log.info("Generated S3 POST upload credential for file: {}", fileKey);
            
            return credentials;
            
        } catch (Exception e) {
            log.error("Failed to generate S3 POST upload credential: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to generate POST upload credential: " + e.getMessage(), e);
        }
    }
    
    /**
     * Generate unique file key with UUID and timestamp
     * 
     * @return Generated file key
     */
    private String generateFileKey() {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String uuid = UUID.randomUUID().toString().replace("-", "");
        return "uploads/" + timestamp + "/" + uuid;
    }
    
    /**
     * Generate full file URL for accessing uploaded file
     * 
     * @param fileKey File key in S3
     * @return Full URL to access the file
     */
    private String generateFileUrl(String fileKey) {
        String endpoint = getS3Endpoint();
        return endpoint + "/" + awsS3Config.getBucketName() + "/" + fileKey;
    }
    
    /**
     * Get S3 endpoint URL
     * 
     * @return S3 endpoint
     */
    private String getS3Endpoint() {
        if (awsS3Config.getEndpoint() != null && !awsS3Config.getEndpoint().trim().isEmpty()) {
            return awsS3Config.getEndpoint();
        }
        return "https://s3." + awsS3Config.getRegion() + ".amazonaws.com";
    }
}
