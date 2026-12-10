# CallBlocker 🛡️📞

![Release](https://img.shields.io/github/v/release/pomikrus/CallBlocker?color=00E676&label=Release)
![Downloads](https://img.shields.io/github/downloads/pomikrus/CallBlocker/total?color=2979FF&label=Downloads)
![Android](https://img.shields.io/badge/Android-10.0%2B-3DDC84?logo=android)

**Блокировщик входящих вызовов для Android 10+ (API 29+)** с режимом «только контакты», определением имён звонящих, подробным журналом, чёрным списком и встроенным автообновлением через GitHub Releases.

**Incoming call blocker for Android 10+ (API 29+)** featuring contacts-only filtering, caller ID name lookup, detailed call history, manual blacklist, and in-app OTA updates via GitHub Releases.

---

## 🇷🇺 Возможности / Features 🇬🇧

* **Фильтрация по контактам / Contacts-Only Whitelist**  
  Автоматически отклоняет все входящие вызовы с номеров, которых нет в телефонной книге (через системный `CallScreeningService`).  
  *Automatically rejects incoming calls from numbers not saved in your phonebook via Android's native `CallScreeningService`.*

* **Определение имён / Caller ID & Contact Lookup**  
  Отображает имя контакта из телефонной книги или сетевое имя определителя номера прямо в журнале и уведомлениях.  
  *Displays saved contact names or network caller ID names in the call log and notifications.*

* **Интерактивный 3D-интерфейс / Interactive 3D UI**  
  Большая кнопка включения/выключения защиты с неоновой подсветкой и анимацией частиц на Jetpack Compose.  
  *Large toggle button with 3D depth, neon glow, and particle VFX built with Jetpack Compose.*

* **Подробный журнал и статистика / Detailed Call Log & Stats**  
  Цветовая индикация статуса вызова, просмотр количества и времени всех звонков с номера, быстрое добавление в контакты или чёрный список.  
  *Color-coded call status, per-number call counter and timestamps, one-tap actions to save to contacts or blacklist.*

* **Двуязычность и настройки / Bilingual UI & Settings**  
  Поддержка русского и английского языков, настраиваемые уведомления о заблокированных вызовах.  
  *Full Russian and English interface support with customizable push notifications for blocked calls.*

* **Обновление внутри приложения / In-App OTA Updates**  
  Проверка новых версий и загрузка APK напрямую из GitHub Releases с полосой прогресса.  
  *Checks for new releases and downloads/installs APKs directly from GitHub Releases with a progress bar.*

---

## 📥 Установка / Installation

1. Перейдите в раздел **[Releases](https://github.com/pomikrus/CallBlocker/releases)** и скачайте последний файл `app-debug.apk`.  
   *Go to **[Releases](https://github.com/pomikrus/CallBlocker/releases)** and download the latest `app-debug.apk`.*
2. Установите APK на смартфон (Android 10.0 или выше) и разрешите доступ к контактам и уведомлениям.  
   *Install the APK on your Android 10+ device and grant Contacts & Notifications permissions.*
3. Назначьте **CallBlocker** приложением для **АОН и спама** по умолчанию.  
   *Set **CallBlocker** as your default **Caller ID & Spam** app.*
4. *(Для Xiaomi / Poco / Redmi)* Включите **Автозапуск** и выберите **Нет ограничений** в разделе *Контроль активности*.  
   *(For Xiaomi / Poco / Redmi) Enable **Autostart** and set Battery saver to **No restrictions**.*
