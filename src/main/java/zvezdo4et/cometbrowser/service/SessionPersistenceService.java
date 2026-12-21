package zvezdo4et.cometbrowser.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import zvezdo4et.cometbrowser.model.TabSession;
import zvezdo4et.cometbrowser.util.AtomicJsonWriter;
import zvezdo4et.cometbrowser.util.UserDataDirUtil;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class SessionPersistenceService {

    private static final Logger LOG = Logger.getLogger(SessionPersistenceService.class.getName());
    private static SessionPersistenceService instance;

    private final ScheduledExecutorService saver = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "Session-Saver");
        t.setDaemon(true);
        return t;
    });
    private ScheduledFuture<?> pendingSave;

    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String, TabSession> sessions = new LinkedHashMap<>();
    private final File sessionFile = new File(
            UserDataDirUtil.getAppDataDir() + File.separator + "sessions.json");

    private SessionPersistenceService() {
    }

    public static SessionPersistenceService getInstance() {
        if (instance == null) instance = new SessionPersistenceService();
        return instance;
    }

    public void initialize() {
        loadFromDisk();
    }

    private void loadFromDisk() {
        if (!sessionFile.exists()) return;
        try {
            List<Map<String, Object>> raw = AtomicJsonWriter.readWithFallback(
                    mapper, sessionFile, new TypeReference<>() {
                    });
            for (Map<String, Object> entry : raw) {
                String id = (String) entry.get("id");
                String profileId = (String) entry.get("profileId");
                if (id == null || profileId == null) {
                    LOG.warning("Пропущена некорректная запись сессии: " + entry);
                    continue;
                }
                int tabOrder = ((Number) entry.getOrDefault("tabOrder", 0)).intValue();
                TabSession session = new TabSession(
                        id,
                        profileId,
                        (String) entry.get("url"),
                        (String) entry.get("title"),
                        (Boolean) entry.getOrDefault("active", true),
                        (Boolean) entry.getOrDefault("closed", false),
                        ((Number) entry.getOrDefault("lastAccessedAt", 0L)).longValue(),
                        tabOrder
                );
                sessions.put(session.getId(), session);
            }
        } catch (IOException e) {
            LOG.warning("Failed to load sessions: " + e.getMessage());
        }
    }

    public void saveAll() {
        synchronized (this) {
            if (pendingSave != null) {
                pendingSave.cancel(false);
                pendingSave = null;
            }
        }
        List<TabSession> snapshot;
        synchronized (sessions) {
            snapshot = new ArrayList<>(sessions.values());
        }
        List<Map<String, Object>> raw = new ArrayList<>();
        for (TabSession s : snapshot) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", s.getId());
            entry.put("profileId", s.getProfileId());
            entry.put("url", s.getUrl());
            entry.put("title", s.getTitle());
            entry.put("active", s.isActive());
            entry.put("closed", s.isClosed());
            entry.put("lastAccessedAt", s.getLastAccessedAt());
            entry.put("tabOrder", s.getTabOrder());
            raw.add(entry);
        }
        try {
            AtomicJsonWriter.write(mapper, sessionFile, raw);
        } catch (IOException e) {
            LOG.warning("Failed to save sessions: " + e.getMessage());
        }
    }

    public TabSession createSession(String profileId, String url, String title) {
        TabSession session = new TabSession(profileId, url, title);
        synchronized (sessions) {
            sessions.put(session.getId(), session);
        }
        scheduleSave();
        return session;
    }

    public void updateSession(TabSession session) {
        synchronized (sessions) {
            sessions.put(session.getId(), session);
        }
        scheduleSave();
    }

    private synchronized void scheduleSave() {
        if (pendingSave != null && !pendingSave.isDone()) return;      // уже запланировано — склеиваем
        pendingSave = saver.schedule(this::saveAllSafe, 600, TimeUnit.MILLISECONDS);
    }

    private synchronized void saveAllSafe() {
        saveAll();
    }

    public void closeSession(String sessionId) {
        TabSession s;
        synchronized (sessions) {
            s = sessions.get(sessionId);
        }
        if (s != null) {
            s.setClosed(true);
            s.setActive(false);
            scheduleSave();
        }
    }

    public List<TabSession> getActiveSessions() {
        List<TabSession> copy;
        synchronized (sessions) {
            copy = new ArrayList<>(sessions.values());
        }
        return copy.stream()
                .filter(s -> !s.isClosed())
                .sorted(java.util.Comparator.comparingInt(TabSession::getTabOrder))
                .collect(Collectors.toList());
    }

    public List<TabSession> getAllSessions() {
        synchronized (sessions) {
            return new ArrayList<>(sessions.values());
        }
    }
}