package com.ec_website.common.config;

import com.amazonaws.auth.AWSCredentials;
import com.amazonaws.auth.AWSStaticCredentialsProvider;
import com.amazonaws.auth.BasicAWSCredentials;
import com.amazonaws.client.builder.AwsClientBuilder;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * AWS S3 Configuration
 * Configures S3 client for file upload operations
 */
@Slf4j
@Configuration
@ConfigurationProperties(prefix = "aws.s3")
@Data
public class AwsS3Config {

    /**
     * AWS Access Key ID
     */
    private String accessKey;

    /**
     * AWS Secret Access Key
     */
    private String secretKey;

    /**
     * AWS Region (e.g., us-east-1, ap-southeast-1)
     */
    private String region;

    /**
     * S3 Bucket Name
     */
    private String bucketName;

    /**
     * Custom S3 Endpoint (optional, for S3-compatible services like MinIO)
     */
    private String endpoint;

    /**
     * Default upload expiration time in minutes
     */
    private Integer defaultExpirationMinutes = 30;

    /**
     * Maximum file size in MB
     */
    private Long maxFileSizeMb = 10L;

    /**
     * Create AmazonS3 client bean
     *
     * @return Configured AmazonS3 client
     */
    @Bean
    public AmazonS3 amazonS3Client() {
        log.info("Initializing AWS S3 client with region: {}, bucket: {}", region, bucketName);

        AWSCredentials credentials = new BasicAWSCredentials(accessKey, secretKey);
        
        AmazonS3ClientBuilder builder = AmazonS3ClientBuilder.standard()
                .withCredentials(new AWSStaticCredentialsProvider(credentials));

        // If custom endpoint is provided, use it (for S3-compatible services)
        if (endpoint != null && !endpoint.trim().isEmpty()) {
            log.info("Using custom S3 endpoint: {}", endpoint);
            builder.withEndpointConfiguration(
                    new AwsClientBuilder.EndpointConfiguration(endpoint, region)
            ).withPathStyleAccessEnabled(true);
        } else {
            // Use standard AWS S3 endpoint
            builder.withRegion(region);
        }

        AmazonS3 s3Client = builder.build();
        
        // Verify bucket exists
        try {
            if (s3Client.doesBucketExistV2(bucketName)) {
                log.info("S3 bucket '{}' exists and is accessible", bucketName);
            } else {
                log.warn("S3 bucket '{}' does not exist. Please create it before using the upload service.", bucketName);
            }
        } catch (Exception e) {
            log.error("Failed to verify S3 bucket existence: {}", e.getMessage());
        }

        return s3Client;
    }
}
