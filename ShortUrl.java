import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ShortUrl {
    private String shortCode;
    private String originalUrl;
    private String userId;
    private int clickLimit;
    private int clickCount;
    private LocalDateTime createdDate;
    private LocalDateTime expiryDate;
    private boolean isActive;

    public ShortUrl(String shortCode, String originalUrl, String userId, int clickLimit, LocalDateTime expiryDate) {
        this.shortCode = shortCode;
        this.originalUrl = originalUrl;
        this.userId = userId;
        this.clickLimit = clickLimit;
        this.clickCount = 0;
        this.createdDate = LocalDateTime.now();
        this.expiryDate = expiryDate;
        this.isActive = true;
    }

    public String getShortCode() {
        return shortCode;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public String getUserId() {
        return userId;
    }

    public int getClickLimit() {
        return clickLimit;
    }

    public int getClickCount() {
        return clickCount;
    }

    public void incrementClickCount() {
        this.clickCount++;
    }

    public LocalDateTime getCreatedDate() {
        return createdDate;
    }

    public LocalDateTime getExpiryDate() {
        return expiryDate;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiryDate);
    }

    public boolean isClickLimitReached() {
        return clickLimit > 0 && clickCount >= clickLimit;
    }

    public boolean canBeUsed() {
        return isActive && !isExpired() && !isClickLimitReached();
    }

    public String getDetailedInfo() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
        StringBuilder info = new StringBuilder();
        
        info.append("Короткая ссылка: ").append(shortCode).append("\n");
        info.append("Оригинальный URL: ").append(originalUrl).append("\n");
        info.append("Создана: ").append(createdDate.format(formatter)).append("\n");
        info.append("Истекает: ").append(expiryDate.format(formatter)).append("\n");
        info.append("Количество переходов: ").append(clickCount);
        
        if (clickLimit > 0) {
            info.append(" / ").append(clickLimit);
        }
        
        info.append("\n");
        info.append("Статус: ");
        
        if (!isActive) {
            info.append("Удалена");
        } else if (isExpired()) {
            info.append("Истек срок действия");
        } else if (isClickLimitReached()) {
            info.append("Достигнут лимит переходов");
        } else {
            info.append("Активна");
        }
        
        return info.toString();
    }

    @Override
    public String toString() {
        return "ShortUrl{" +
                "shortCode='" + shortCode + '\'' +
                ", originalUrl='" + originalUrl + '\'' +
                ", clickCount=" + clickCount +
                ", clickLimit=" + clickLimit +
                '}';
    }
}
