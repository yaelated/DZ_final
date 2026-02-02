import java.util.*;
import java.net.URI;
import java.awt.Desktop;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.io.*;
import java.nio.file.*;

public class URL_main {
    private static final Scanner scanner = new Scanner(System.in);
    private static final URL_service service = new URL_service();
    private static String currentUserId = null;
    private static final String UUID_FILE = "user_uuid.txt";

    public static void main(String[] args) {
        // Загружаем UUID из файла при запуске
        loadUserIdFromFile();
        
        System.out.println("=== Сервис сокращения ссылок ===\n");
        if (currentUserId != null) {
            System.out.println("Ваш сохраненный UUID: " + currentUserId + "\n");
        }
        
        while (true) {
            showMenu();
            String choice = scanner.nextLine().trim();
            
            try {
                switch (choice) {
                    case "1":
                        createShortUrl();
                        break;
                    case "2":
                        openShortUrl();
                        break;
                    case "3":
                        showMyLinks();
                        break;
                    case "4":
                        deleteLink();
                        break;
                    case "5":
                        showLinkInfo();
                        break;
                    case "6":
                        changeUserId();
                        break;
                    case "7":
                        System.out.println("Выход из программы. До свидания!");
                        return;
                    default:
                        System.out.println("Неверный выбор. Попробуйте снова.\n");
                }
            } catch (Exception e) {
                System.out.println("Ошибка: " + e.getMessage() + "\n");
            }
        }
    }

    private static void showMenu() {
        System.out.println("--- Меню ---");
        System.out.println("1. Создать короткую ссылку");
        System.out.println("2. Перейти по короткой ссылке");
        System.out.println("3. Показать мои ссылки");
        System.out.println("4. Удалить ссылку");
        System.out.println("5. Информация о ссылке");
        System.out.println("6. Ввести/сменить UUID");
        System.out.println("7. Выход");
        System.out.print("\nВыберите действие: ");
    }

    private static void createShortUrl() {
        System.out.print("\nВведите длинный URL: ");
        String longUrl = scanner.nextLine().trim();
        
        if (longUrl.isEmpty()) {
            System.out.println("URL не может быть пустым!\n");
            return;
        }

        System.out.print("Введите максимальное количество переходов (0 - без ограничений): ");
        int clickLimit;
        try {
            clickLimit = Integer.parseInt(scanner.nextLine().trim());
            if (clickLimit < 0) {
                System.out.println("Количество переходов не может быть отрицательным!\n");
                return;
            }
        } catch (NumberFormatException e) {
            System.out.println("Неверный формат числа!\n");
            return;
        }

        // Генерируем UUID пользователя при первом запросе
        if (currentUserId == null) {
            currentUserId = UUID.randomUUID().toString();
            saveUserIdToFile();
            System.out.println("\n✓ Вам присвоен новый UUID: " + currentUserId);
            System.out.println("(UUID сохранён в файл '" + UUID_FILE + "')\n");
        }

        ShortUrl shortUrl = service.createShortUrl(longUrl, currentUserId, clickLimit);
        
        System.out.println("✓ Короткая ссылка создана успешно!");
        System.out.println("─────────────────────────────────────────────────────");
        System.out.println("Короткая ссылка: " + shortUrl.getShortCode());
        System.out.println("Истекает: " + shortUrl.getExpiryDate().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")));
        System.out.println("Лимит переходов: " + (clickLimit == 0 ? "без ограничений" : clickLimit));
        System.out.println("─────────────────────────────────────────────────────\n");
    }

    private static void openShortUrl() {
        System.out.print("\nВведите короткую ссылку: ");
        String shortCode = scanner.nextLine().trim();
        
        if (shortCode.isEmpty()) {
            System.out.println("Ссылка не может быть пустой!\n");
            return;
        }

        try {
            String originalUrl = service.getOriginalUrl(shortCode);
            
            System.out.println("\nПереход на: " + originalUrl);
            
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(new URI(originalUrl));
                System.out.println("✓ Ссылка открыта в браузере!\n");
            } else {
                System.out.println("⚠ Открытие браузера не поддерживается на этой системе.");
                System.out.println("Скопируйте ссылку вручную: " + originalUrl + "\n");
            }
        } catch (Exception e) {
            System.out.println("Ошибка: " + e.getMessage() + "\n");
        }
    }

    private static void showMyLinks() {
        if (currentUserId == null) {
            System.out.println("\n⚠ У вас еще нет UUID. Создайте ссылку или введите существующий UUID (пункт 6).\n");
            return;
        }

        List<ShortUrl> userLinks = service.getUserLinks(currentUserId);
        
        if (userLinks.isEmpty()) {
            System.out.println("\nУ вас нет активных ссылок.\n");
            return;
        }

        System.out.println("\n=== Ваши ссылки ===\n");
        
        // Разделяем ссылки на активные и недоступные
        List<ShortUrl> activeLinks = new ArrayList<>();
        List<ShortUrl> unavailableLinks = new ArrayList<>();
        
        for (ShortUrl link : userLinks) {
            if (link.canBeUsed()) {
                activeLinks.add(link);
            } else {
                unavailableLinks.add(link);
            }
        }
        
        // Показываем активные ссылки
        if (!activeLinks.isEmpty()) {
            System.out.println("✓ АКТИВНЫЕ ССЫЛКИ:");
            System.out.println("─────────────────────────────────────────────────────");
            for (ShortUrl link : activeLinks) {
                System.out.println(link.getDetailedInfo());
                System.out.println("─────────────────────────────────────────────────────");
            }
        }
        
        // Показываем недоступные ссылки с предупреждениями
        if (!unavailableLinks.isEmpty()) {
            System.out.println("\n⚠ НЕДОСТУПНЫЕ ССЫЛКИ (требуется внимание!):");
            System.out.println("═════════════════════════════════════════════════════");
            for (ShortUrl link : unavailableLinks) {
                System.out.println(link.getDetailedInfo());
                
                // Чёткое уведомление о причине недоступности
                if (link.isExpired()) {
                    System.out.println("🔴 УВЕДОМЛЕНИЕ: Срок действия ссылки истёк!");
                } else if (link.isClickLimitReached()) {
                    System.out.println("🔴 УВЕДОМЛЕНИЕ: Исчерпан лимит переходов!");
                } else if (!link.isActive()) {
                    System.out.println("🔴 УВЕДОМЛЕНИЕ: Ссылка была удалена!");
                }
                
                System.out.println("═════════════════════════════════════════════════════");
            }
            System.out.println("\n💡 Совет: Удалите недоступные ссылки через пункт меню 4\n");
        }
        
        System.out.println();
    }

    private static void deleteLink() {
        if (currentUserId == null) {
            System.out.println("\nУ вас нет созданных ссылок.\n");
            return;
        }

        System.out.print("\nВведите короткую ссылку для удаления: ");
        String shortCode = scanner.nextLine().trim();
        
        try {
            service.deleteLink(shortCode, currentUserId);
            System.out.println("✓ Ссылка успешно удалена!\n");
        } catch (Exception e) {
            System.out.println("Ошибка: " + e.getMessage() + "\n");
        }
    }

    private static void showLinkInfo() {
        System.out.print("\nВведите короткую ссылку: ");
        String shortCode = scanner.nextLine().trim();
        
        try {
            ShortUrl link = service.getLinkInfo(shortCode);
            System.out.println("\n=== Информация о ссылке ===");
            System.out.println(link.getDetailedInfo());
            System.out.println();
        } catch (Exception e) {
            System.out.println("Ошибка: " + e.getMessage() + "\n");
        }
    }

    private static void changeUserId() {
        System.out.println("\n=== Управление UUID ===");
        
        if (currentUserId != null) {
            System.out.println("Текущий UUID: " + currentUserId);
            System.out.print("\nВыберите действие:\n1. Ввести существующий UUID\n2. Создать новый UUID\n3. Отмена\nВаш выбор: ");
        } else {
            System.out.print("\nВыберите действие:\n1. Ввести существующий UUID\n2. Создать новый UUID\n3. Отмена\nВаш выбор: ");
        }
        
        String choice = scanner.nextLine().trim();
        
        switch (choice) {
            case "1":
                System.out.print("\nВведите UUID: ");
                String newUuid = scanner.nextLine().trim();
                
                if (newUuid.isEmpty()) {
                    System.out.println("UUID не может быть пустым!\n");
                    return;
                }
                
                // Проверяем формат UUID (базовая валидация)
                try {
                    UUID.fromString(newUuid);
                    currentUserId = newUuid;
                    saveUserIdToFile();
                    System.out.println("✓ UUID успешно установлен: " + currentUserId + "\n");
                } catch (IllegalArgumentException e) {
                    System.out.println("⚠ Неверный формат UUID! Попробуйте снова.\n");
                }
                break;
                
            case "2":
                currentUserId = UUID.randomUUID().toString();
                saveUserIdToFile();
                System.out.println("✓ Новый UUID создан и сохранён: " + currentUserId);
                System.out.println("(Сохраните его для управления своими ссылками)\n");
                break;
                
            case "3":
                System.out.println("Отмена.\n");
                break;
                
            default:
                System.out.println("Неверный выбор.\n");
        }
    }

    private static void loadUserIdFromFile() {
        try {
            Path path = Paths.get(UUID_FILE);
            if (Files.exists(path)) {
                String uuid = new String(Files.readAllBytes(path)).trim();
                if (!uuid.isEmpty()) {
                    // Проверяем формат UUID
                    UUID.fromString(uuid);
                    currentUserId = uuid;
                }
            }
        } catch (Exception e) {
            // Если файл не найден или формат неверный, просто игнорируем
            currentUserId = null;
        }
    }

    private static void saveUserIdToFile() {
        try {
            if (currentUserId != null) {
                Files.write(Paths.get(UUID_FILE), currentUserId.getBytes());
            }
        } catch (IOException e) {
            System.out.println("⚠ Предупреждение: не удалось сохранить UUID в файл.");
        }
    }

}
