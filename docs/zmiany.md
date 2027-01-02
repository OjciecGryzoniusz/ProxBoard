**ProxBoard 2.2.0 (build 8)** pozwala zostawić panel na wspólnym tablecie w trybie podglądu i otrzymywać powiadomienia o awariach.

## Co się zmieniło od 2.1.0

- **Kiosk** utrzymuje panel na pełnym ekranie i blokuje edycję. Wyjście przez kłódkę wymaga PIN-u lub biometrii. Opcjonalnie można poprosić Androida o przypięcie ekranu.
- **Ochrona dostępu** pozwala ustawić PIN aplikacji i odblokowywanie biometrią. Po przejściu do tła aplikacja się blokuje. Możesz też wybrać **☰ → Zablokuj aplikację**.
- **Zapamiętywanie sesji** pozwala wrócić do PVE po odblokowaniu, dopóki serwer akceptuje bilet. Aplikacja szyfruje zapisany bilet na urządzeniu. Nie zapisuje hasła do serwera.
- **Alerty klastra** informują o utracie połączenia z API, niedostępnych węzłach i zatrzymanych ulubionych CT i VM. Możesz ustawić progi dla CPU, RAM i zajętości magazynów.
- **Monitoring usług** sprawdza do ośmiu adresów HTTPS lub TCP. Dzwonek otwiera centrum alertów z czasami odpowiedzi i historią 50 ostatnich zdarzeń.
- **Powiadomienia** informują o awarii i powrocie do normy. Wybierz, czy zgłosić problem po jednym, dwóch czy trzech kolejnych błędach.

Odczyty PVE działają przy widocznym panelu, również w kiosku. W tle Android może sprawdzać usługi HTTPS i TCP co około 15 minut. System może opóźniać te testy.

## Jak włączyć nowe funkcje

Dotknij **czterech kwadratów** w prawym górnym rogu. W zakładce **Ochrona** ustaw lokalny PIN i wybierz opcje kiosku. W zakładce **Alerty** włącz monitoring i ustaw progi. Zatwierdź przyciskiem **Zapisz**.

## Podstawowe funkcjonalności

- Logowanie przez HTTPS z obsługą TOTP i automatyczne wykrywanie zasobów PVE.
- Wykresy, wyszukiwarka, ulubione oraz osobne układy kafelków dla klastra i węzłów.
- Sterowanie CT i VM, edycja zasobów, tworzenie i usuwanie gości oraz konfiguracja węzłów.
- Polski i angielski interfejs oraz aktualizacje przez GitHub Releases.

## Instalacja i aktualizacja

Pobierz **ProxBoard-2.2.0.apk** z sekcji **Assets** i otwórz plik na urządzeniu z Androidem 8.0 lub nowszym. Wersje 1.0.0, 2.0.0 i 2.1.0 możesz zaktualizować bez odinstalowywania. Obok APK znajdziesz sumę SHA-256.

## Roadmap

**Wydane**

- **1.0.0** — podgląd klastra, węzłów, CT i VM.
- **2.0.0** — zarządzanie CT i VM, ustawienia węzłów i obsługa języków PL/EN.
- **2.1.0** — personalizacja, wyszukiwanie, ulubione, filtry i sortowanie.
- **2.2.0** — kiosk, PIN, biometria i zapis sesji. W tej wersji znalazły się też alerty i monitoring usług planowane pierwotnie na 2.3.0.

**Kolejne etapy**

- **2.4.0** — wbudowany terminal i konsola noVNC.
- **2.5.0** — kopie zapasowe, migawki CT i VM oraz historia zadań.
- **3.0.0** — profile połączeń, obsługa wielu klastrów i migracje między węzłami.

[Pełna roadmapa projektu](https://github.com/OjciecGryzoniusz/ProxBoard#roadmap)

[Porównaj z 2.1.0](https://github.com/OjciecGryzoniusz/ProxBoard/compare/v2.1.0...v2.2.0)
