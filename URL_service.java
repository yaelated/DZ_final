import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

public class URL_service {
    private static final String BASE_URL = "clck.ru/";
    private static final int LINK_LIFETIME_HOURS = 24; // Время жизни ссылки - 24 часа
    private static final int SHORT_CODE_LENGTH = 6;
    
    private final Map<String, ShortUrl> shortUrlStorage = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanupScheduler = Executors.newScheduledThreadPool(1);
    private final Random random = new Random();

    public URL_service() {
        // Запускаем фоновую задачу для очистки истекших ссылок каждые 5 минут
        cleanupScheduler.scheduleAtFixedRate(
            this::cleanupExpiredLinks,
            5,
            5,
            TimeUnit.MINUTES
        );
    }


    public ShortUrl createShortUrl(String originalUrl, String userId, int clickLimit) {
        if (originalUrl == null || originalUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("URL не может быть пустым");
        }

        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("ID пользователя не может быть пустым");
        }

        // Создаем уникальный короткий код
        String shortCode = generateShortCode(originalUrl, userId);
        
        // Вычисляем дату истечения
        LocalDateTime expiryDate = LocalDateTime.now().plusHours(LINK_LIFETIME_HOURS);
        
        // Создаем объект короткой ссылки
        ShortUrl shortUrl = new ShortUrl(BASE_URL + shortCode, originalUrl, userId, clickLimit, expiryDate);
        
        // Сохраняем в хранилище
        shortUrlStorage.put(BASE_URL + shortCode, shortUrl);
        
        return shortUrl;
    }


    public String getOriginalUrl(String shortCode) throws Exception {
        // Удаляем протухшие ссылки перед проверкой
        cleanupExpiredLinks();
        
        // Нормализуем ввод: добавляем префикс, если его нет
        if (!shortCode.startsWith(BASE_URL)) {
            shortCode = BASE_URL + shortCode;
        }
        
        ShortUrl shortUrl = shortUrlStorage.get(shortCode);
        
        if (shortUrl == null) {
            throw new Exception("Ссылка не найдена");
        }

        // Проверяем, истек ли срок действия
        if (shortUrl.isExpired()) {
            shortUrlStorage.remove(shortCode);
            throw new Exception("⚠ Срок действия ссылки истек. Ссылка была удалена.");
        }

        // Проверяем, достигнут ли лимит переходов
        if (shortUrl.isClickLimitReached()) {
            throw new Exception("⚠ Достигнут лимит переходов по данной ссылке (" + 
                              shortUrl.getClickLimit() + " переходов)");
        }

        // Проверяем, активна ли ссылка
        if (!shortUrl.isActive()) {
            throw new Exception("Ссылка неактивна или была удалена");
        }

        // Увеличиваем счетчик переходов
        shortUrl.incrementClickCount();
        
        // Если достигнут лимит после этого перехода, уведомляем
        if (shortUrl.isClickLimitReached()) {
            System.out.println("\n⚠ ВНИМАНИЕ: Это был последний доступный переход по данной ссылке!");
        }

        return shortUrl.getOriginalUrl();
    }

    /**
     * Получает список всех ссылок пользователя (включая недоступные)
     */
    public List<ShortUrl> getUserLinks(String userId) {
        cleanupExpiredLinks();
        
        List<ShortUrl> userLinks = new ArrayList<>();
        
        for (ShortUrl shortUrl : shortUrlStorage.values()) {
            if (shortUrl.getUserId().equals(userId)) {
                userLinks.add(shortUrl);
            }
        }
        
        // Сортируем по дате создания (новые сначала)
        userLinks.sort((a, b) -> b.getCreatedDate().compareTo(a.getCreatedDate()));
        
        return userLinks;
    }

    /**
     * Удаляет ссылку (только владелец может удалить)
     */
    public void deleteLink(String shortCode, String userId) throws Exception {
        // Нормализуем ввод: добавляем префикс, если его нет
        if (!shortCode.startsWith(BASE_URL)) {
            shortCode = BASE_URL + shortCode;
        }
        
        ShortUrl shortUrl = shortUrlStorage.get(shortCode);
        
        if (shortUrl == null) {
            throw new Exception("Ссылка не найдена");
        }

        if (!shortUrl.getUserId().equals(userId)) {
            throw new Exception("У вас нет прав для удаления этой ссылки");
        }

        shortUrl.setActive(false);
        shortUrlStorage.remove(shortCode);
    }

    /**
     * Получает информацию о ссылке
     */
    public ShortUrl getLinkInfo(String shortCode) throws Exception {
        // Нормализуем ввод: добавляем префикс, если его нет
        if (!shortCode.startsWith(BASE_URL)) {
            shortCode = BASE_URL + shortCode;
        }
        
        ShortUrl shortUrl = shortUrlStorage.get(shortCode);
        
        if (shortUrl == null) {
            throw new Exception("Ссылка не найдена");
        }

        return shortUrl;
    }

    /**
     * Генерирует уникальный короткий код
     */
    private String generateShortCode(String originalUrl, String userId) {
        // Используем комбинацию URL, userId и timestamp для уникальности
        String input = originalUrl + userId + System.nanoTime();
        
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            
            // Конвертируем первые байты хэша в base62 строку
            StringBuilder shortCode = new StringBuilder();
            String chars = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
            
            for (int i = 0; i < SHORT_CODE_LENGTH && i < hash.length; i++) {
                int index = Math.abs(hash[i]) % chars.length();
                shortCode.append(chars.charAt(index));
            }
            
            // Добавляем случайные символы, если длина меньше требуемой
            while (shortCode.length() < SHORT_CODE_LENGTH) {
                shortCode.append(chars.charAt(random.nextInt(chars.length())));
            }
            
            // Проверяем уникальность и генерируем заново при конфликте
            String code = shortCode.toString();
            if (shortUrlStorage.containsKey(BASE_URL + code)) {
                return generateShortCode(originalUrl + random.nextInt(), userId);
            }
            
            return code;
            
        } catch (Exception e) {
            // В случае ошибки используем простой случайный генератор
            return generateRandomCode();
        }
    }

    /**
     * Генерирует случайный код (запасной вариант)
     */
    private String generateRandomCode() {
        String chars = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
        StringBuilder code = new StringBuilder();
        
        for (int i = 0; i < SHORT_CODE_LENGTH; i++) {
            code.append(chars.charAt(random.nextInt(chars.length())));
        }
        
        return code.toString();
    }

    /**
     * Очищает истекшие ссылки из хранилища
     */
    private void cleanupExpiredLinks() {
        LocalDateTime now = LocalDateTime.now();
        List<String> toRemove = new ArrayList<>();
        
        for (Map.Entry<String, ShortUrl> entry : shortUrlStorage.entrySet()) {
            ShortUrl shortUrl = entry.getValue();
            
            if (shortUrl.isExpired() || !shortUrl.isActive()) {
                toRemove.add(entry.getKey());
            }
        }
        
        for (String key : toRemove) {
            shortUrlStorage.remove(key);
        }
        
        if (!toRemove.isEmpty()) {
            System.out.println("[Система] Удалено истекших ссылок: " + toRemove.size());
        }
    }

    /**
     * Получает общую статистику
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("total_links", shortUrlStorage.size());
        stats.put("active_links", shortUrlStorage.values().stream().filter(ShortUrl::isActive).count());
        return stats;
    }

    /**
     * Завершает работу сервиса
     */
    public void shutdown() {
        cleanupScheduler.shutdown();
        try {
            if (!cleanupScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                cleanupScheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            cleanupScheduler.shutdownNow();
        }
    }
}
