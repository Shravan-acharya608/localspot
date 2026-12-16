package com.foodspot.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/**
 * Optional Firebase Admin SDK bridge.
 * Runs seamlessly in Local H2 Demo Mode when no service-account key is configured.
 */
@Component
public class FirebaseConfig {

    private static final Logger log = LoggerFactory.getLogger(FirebaseConfig.class);

    @Value("${foodspot.firebase.enabled:false}")
    private boolean enabled;

    @Value("${foodspot.firebase.service-account-path:}")
    private String serviceAccountPath;

    @Value("${foodspot.firebase.project-id:food-spot-local-demo}")
    private String projectId;

    private boolean initialized = false;

    @PostConstruct
    public void init() {
        if (!enabled || serviceAccountPath == null || serviceAccountPath.isBlank()) {
            log.info("FoodSpot Firebase Admin SDK disabled — running in Local H2 Demo Mode.");
            return;
        }
        try {
            Path keyPath = Path.of(serviceAccountPath);
            if (!Files.exists(keyPath)) {
                log.warn("Firebase key not found at {} — falling back to Local H2 Demo Mode.", serviceAccountPath);
                return;
            }
            if (FirebaseApp.getApps().isEmpty()) {
                try (FileInputStream serviceAccount = new FileInputStream(keyPath.toFile())) {
                    FirebaseOptions options = FirebaseOptions.builder()
                            .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                            .setProjectId(projectId)
                            .build();
                    FirebaseApp.initializeApp(options);
                }
            }
            initialized = true;
            log.info("Firebase Admin SDK initialized for project {}", projectId);
        } catch (Exception ex) {
            log.warn("Firebase Admin SDK init failed ({}) — continuing in Local H2 Demo Mode.", ex.getMessage());
        }
    }

    public boolean isFirestoreReady() {
        return initialized;
    }

    public void syncDocumentIfEnabled(String collection, String docId, Map<String, Object> fields) {
        if (!initialized) {
            return;
        }
        try {
            Firestore db = FirestoreClient.getFirestore();
            db.collection(Objects.requireNonNull(collection))
                    .document(Objects.requireNonNull(docId))
                    .set(Objects.requireNonNull(fields));
        } catch (Exception ex) {
            log.warn("Firestore async sync failed for {}/{}: {}", collection, docId, ex.getMessage());
        }
    }
}
