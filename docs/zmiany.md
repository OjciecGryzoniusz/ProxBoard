ProxBoard to panel Proxmox VE na tablety i telefony z Androidem 8.0 lub nowszym. Po zalogowaniu zobaczysz cały klaster. Z menu ☰ w lewym dolnym rogu możesz wybrać jeden węzeł, a z kafelka przejść do szczegółów i ustawień.

## Podstawowe funkcjonalności

- Logowanie przez HTTPS po domenie lub adresie IP, wybór domeny logowania i obsługa kodów TOTP.
- Automatyczne wykrywanie węzłów, kontenerów LXC (CT) i maszyn wirtualnych (VM). Ikony usług są dopasowywane do nazw.
- Podgląd CPU, RAM, czasu pracy, dysków, wolnego miejsca w magazynach i sieci. Wykresy CPU i RAM obejmują godzinę, dobę, tydzień lub miesiąc.
- Start, wyłączenie, restart, wstrzymanie, wznowienie, wymuszone zatrzymanie i twardy reset. Wstrzymywanie LXC jest eksperymentalne.
- Edycja rdzeni i limitu CPU, RAM, swapu CT, powiększanie dysków i dodawanie wolumenów.
- Ustawienia CT i VM obejmują nazwę, etykiety, notatki, autostart i ochronę przed usunięciem. W CT można też zmienić DNS, IPv4, most, VLAN i zaporę.
- Tworzenie CT z szablonu i VM z ISO lub pustym dyskiem. Usuwanie wyłączonych CT i VM po potwierdzeniu ID i nazwy.
- Konfiguracja węzła obejmuje DNS, strefę czasową, notatki, opóźnienie autostartu, ustawienia pamięci i Wake-on-LAN.
- Polski i angielski interfejs, pełny ekran, blokada wygaszania, regulowane odświeżanie i aktualizacje przez GitHub Releases.

## Instalacja i aktualizacja

Pobierz ProxBoard-2.0.0.apk z sekcji Assets i otwórz go w Androidzie. Wersję 1.0.0 możesz zaktualizować bez odinstalowywania. Obok APK znajdziesz plik z sumą SHA-256.

Dostępne działania zależą od uprawnień konta i wersji PVE. Usunięcie CT lub VM jest trwałe i obejmuje jego wolumeny oraz migawki. Przed potwierdzeniem sprawdź kopię zapasową.

## Roadmap

Propozycje dalszego rozwoju w sugerowanej kolejności. Zakres i terminy pozostają otwarte.

- Wygodniejsza obsługa większych klastrów — wyszukiwanie po nazwie i ID, ulubione kafelki oraz filtry stanu.
- Monitoring i alerty — powiadomienia o niedostępnym węźle, wysokim zużyciu RAM i małej ilości wolnego miejsca w magazynie.
- Zadania i kopie zapasowe — dziennik zadań klastra, podgląd ostatnich kopii oraz obsługa migawek CT i VM.
- Praca z wieloma serwerami — profile połączeń, przełączanie klastrów i migracja CT lub VM między węzłami.
