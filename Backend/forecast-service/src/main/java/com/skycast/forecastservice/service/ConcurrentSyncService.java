package com.skycast.forecastservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Service pour gérer la synchronisation concurrente par ville.
 * Garantit qu'une seule synchronisation est en cours par villeId à la fois.
 * Les requêtes concurrentes attendent que la première sync soit terminée.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConcurrentSyncService {

    private static final ConcurrentHashMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    /**
     * Exécute une action de synchronisation avec un verrou par villeId.
     * Garantit que seule une synchronisation se fait à la fois pour chaque ville.
     * 
     * @param villeId L'identifiant de la ville
     * @param syncAction L'action à exécuter
     * @throws Exception si l'action lève une exception
     */
    public void executeSyncLocked(String villeId, SyncAction syncAction) throws Exception {
        // Get or create lock for this city
        ReentrantLock lock = locks.computeIfAbsent(villeId, k -> new ReentrantLock());

        lock.lock();
        try {
            log.debug("[MS3-ConcurrentSync] Acquired lock for villeId={}", villeId);
            syncAction.execute();
            log.debug("[MS3-ConcurrentSync] Released lock for villeId={}", villeId);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Functional interface for sync actions
     */
    @FunctionalInterface
    public interface SyncAction {
        void execute() throws Exception;
    }
}
