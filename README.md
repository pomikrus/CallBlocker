# CallBlocker 🛡️📞

**Блокировщик входящих вызовов для Android 10+ (API 29+)** с режимом «только контакты», журналом звонков, чёрным списком и встроенным автообновлением через GitHub Releases.

**Incoming call blocker for Android 10+ (API 29+)** featuring contacts-only filtering, detailed call history, manual blacklist, and in-app OTA updates via GitHub Releases.

---

## 🇷🇺 Возможности / Features 🇬🇧

* **Фильтрация по контактам / Contacts-Only Whitelist**  
  Автоматически отклоняет все входящие вызовы с номеров, которых нет в телефонной книге (работает через системный `CallScreeningService`).  
  *Automatically rejects incoming calls from numbers not saved in your phonebook via Android's native `CallScreeningService`.*

* **Интерактивный 3D-интерфейс / Interactive 3D UI**  
  Большая кнопка включения/выключения защиты с неоновой подсветкой и анимацией частиц на Jetpack Compose.  
  *Large toggle button with 3D depth, neon glow, and particle VFX built with Jetpack Compose.*

* **Подробный журнал и статистика / Detailed Call Log & Stats**  
  Цветовая индикация статуса вызова, просмотр количества и времени всех звонков с конкретного номера, быстрое добавление в контакты или чёрный список.  
  *Color-coded call status, per-number call counter and timestamps, one-tap actions to save to contacts or blacklist.*

* **Уведомления и настройки / Notifications & Settings**  
  Настраиваемые системные уведомления о заблокированных вызовах.  
  *Customizable push notifications for blocked calls.*

* **Обновление внутри приложения / In-App OTA Updates**  
  Проверка новых версий и загрузка APK напрямую из GitHub Releases с индикатором прогресса.  
  *Checks for new releases and downloads/installs APKs directly from GitHub Releases with a progress bar.*

---

## 📱 Системные требования / Requirements
* **ОС / OS:** Android 10.0 (API 29) и выше / and higher
* **Разрешения / Permissions:** Доступ к контактам, роль «АОН и спам» по умолчанию, уведомления (Android 13+) / Contacts access, default Caller ID & Spam app role, Notifications (Android 13+)
