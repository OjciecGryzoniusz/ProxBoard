**ProxBoard 2.1.0 (build 7)** pozwala szybciej znaleźć kontener lub maszynę wirtualną i ustawić osobny układ kafelków dla całego klastra oraz każdego węzła.

## Co się zmieniło od 2.0.0

- **Wyszukiwarka i filtry.** Szukaj po nazwie, ID, węźle, typie, tagu PVE lub kategorii. Możesz łączyć słowa i pomijać polskie znaki. Filtry typu i stanu działają też w widoku ulubionych.
- **Ulubione.** Gwiazdka na kafelku dodaje CT lub VM do ulubionych. Gwiazdka przy wyszukiwarce pokazuje tylko oznaczone usługi. Możesz też przypiąć je na początku listy.
- **Sortowanie.** Wybierz ID, nazwę, węzeł, stan, obciążenie CPU, zajęty RAM, pojemność dysku lub czas pracy. W trybie ręcznym przeciągnij kafelek albo wpisz jego pozycję.
- **Kategorie i ikony.** Dotknij ikony usługi, aby nadać kategorię lub wybrać obraz z urządzenia. Kafelki możesz grupować według kategorii.
- **Personalizacja.** Wybierz jeden z trzech rozmiarów kafelków i zdecyduj, które odczyty pokazywać. Włącz czarne tło AMOLED i ustaw kolor akcentu z palety, kodu HEX lub systemu (Android 12+).
- **Ustawienia w jednym miejscu.** Otwiera je wyłącznie ikona czterech kwadratów w prawym górnym rogu. Przycisk **Zapisz** zatwierdza zmiany w obu zakładkach — **Ogólne** i **Personalizacja**. W menu ☰ pozostają wybór widoku, aktualizacje i wylogowanie.
- **Więcej miejsca na telefonie.** Dotknij nagłówka listy węzłów, aby ją zwinąć i odsłonić kafelki CT i VM.

Układ, ikony, kategorie i ulubione są zapisywane lokalnie na urządzeniu. Zmiana wyglądu panelu nie modyfikuje konfiguracji Proxmoxa.

## Podstawowe funkcjonalności

- Logowanie przez HTTPS z obsługą TOTP, automatyczne wykrywanie węzłów, kontenerów LXC i maszyn wirtualnych.
- Monitoring CPU, RAM, dysków, magazynów i sieci oraz wykresy obciążenia.
- Zarządzanie zasilaniem, edycja zasobów, tworzenie i usuwanie CT i VM oraz konfiguracja węzłów.
- Polski i angielski interfejs, pełny ekran, blokada wygaszania i aktualizacje przez GitHub Releases.

## Instalacja i aktualizacja

Pobierz **ProxBoard-2.1.0.apk** z sekcji **Assets** i otwórz plik na urządzeniu z Androidem 8.0 lub nowszym. Wersje 1.0.0 i 2.0.0 z tego projektu możesz zaktualizować bez odinstalowywania. Obok APK znajdziesz sumę SHA-256.

## Roadmap

Planowane funkcje i kolejność mogą się zmienić.

- **2.2.0** — tryb kiosku, PIN, biometria i zapamiętywanie sesji.
- **2.3.0** — alerty i monitorowanie dostępności usług.
- **2.4.0** — kopie zapasowe, migawki i historia zadań.
- **2.5.0** — migracje oraz obsługa wielu klastrów.

[Pełna lista zmian od 2.0.0](https://github.com/OjciecGryzoniusz/ProxBoard/compare/v2.0.0...v2.1.0)
