# ProxBoard

**Panel Proxmox VE na tablety i telefony z Androidem 8.0 lub nowszym.** Na jednym ekranie sprawdzisz kondycję klastra, obciążenie węzłów i stan usług. Dotknij kafelka, aby zobaczyć wykresy, zmienić zasoby lub uruchomić kontener LXC (CT) albo maszynę wirtualną (VM).

**[Pobierz APK 2.2.0](https://github.com/OjciecGryzoniusz/ProxBoard/releases/download/v2.2.0/ProxBoard-2.2.0.apk)** · [Co się zmieniło](https://github.com/OjciecGryzoniusz/ProxBoard/releases/tag/v2.2.0) · [Ochrona i kiosk](#ochrona-i-tryb-kiosku) · [Alerty i usługi](#alerty-i-usługi) · [Pierwsze połączenie](#pierwsze-połączenie) · [Roadmap](#roadmap)

![Panel klastra z węzłami po lewej i kafelkami CT oraz VM po prawej](docs/panel.png)

*Widok tabletu 1280 × 800 z Androidem 8. Dane na zrzutach pochodzą z symulatora API. Po zalogowaniu aplikacja pobierze listę węzłów i usług z Twojego Proxmoxa.*

## Podstawowe funkcjonalności

| Obszar | Co możesz zrobić |
| --- | --- |
| Połączenie z PVE | Zaloguj się przez HTTPS, podając domenę lub adres IP, login i hasło. Wybierz domenę logowania z serwera i w razie potrzeby podaj kod TOTP. |
| Klaster i węzły | Przełączaj widok między całym klastrem a jednym węzłem. Sprawdzaj stan węzłów, CPU, RAM, czas pracy i miejsce w magazynach. |
| Kafelki CT i VM | Rozpoznawaj usługi po ikonach dopasowanych do nazw. Po dotknięciu kafelka zobaczysz dyski, sieć oraz historię CPU i RAM z godziny, doby, tygodnia lub miesiąca. |
| Wyszukiwanie i filtry | Szukaj po nazwie, ID, węźle, typie, tagu PVE lub kategorii. Zawęź widok według stanu albo pokaż tylko ulubione. |
| Układ panelu | Wybierz rozmiar i parametry kafelków, ustaw kolejność lub grupowanie, zmień ikony i kolor akcentu. Każdy węzeł i cały klaster mogą mieć inny układ. |
| Sterowanie | Uruchamiaj, wyłączaj, restartuj, wstrzymuj i wznawiaj CT i VM. W razie potrzeby możesz wymusić zatrzymanie albo twardy reset. |
| Zasoby | Zmieniaj liczbę rdzeni, limit CPU, przydział RAM i swap kontenera. Powiększaj dyski oraz dodawaj wolumeny CT i dyski VM. |
| Konfiguracja | Edytuj nazwy, notatki, etykiety, autostart, kolejność i ochronę przed usunięciem. W CT skonfigurujesz też DNS, IPv4, most, VLAN i zaporę interfejsu. |
| Tworzenie i usuwanie | Utwórz CT z szablonu lub VM z ISO albo z pustym dyskiem. Usunięcie wyłączonego CT lub VM wymaga przepisania ID i nazwy oraz potwierdzenia ryzyka. |
| Ustawienia węzła | Zmień DNS, strefę czasową, notatki, opóźnienie startu gości, cel zużycia RAM dla ballooningu i adres MAC dla Wake-on-LAN. |
| Panel na tablecie | Wybierz polski lub angielski, interwał odświeżania, pełny ekran, blokadę wygaszania i widoczność wyłączonych CT i VM. |
| Ochrona i kiosk | Włącz PIN, biometrię lub zaszyfrowany zapis sesji. Na wspólnym ekranie korzystaj z kiosku z blokadą edycji. |
| Alerty | Sprawdzaj stan klastra oraz usług HTTPS i TCP. Zobacz historię awarii i przywrócenia działania. |
| Aktualizacje | Sprawdzaj stabilne wydania na GitHubie ręcznie lub raz dziennie. Pobierz APK i zatwierdź instalację w Androidzie. |

**Przed pierwszą zmianą** sprawdź nazwę, ID i węzeł. Dostępność działań zależy od uprawnień konta i wersji PVE. Do stałego wyświetlania danych na tablecie warto użyć konta tylko do odczytu.

## Ochrona i tryb kiosku

Dotknij **czterech kwadratów → Ochrona**. Ustawienia są dostępne wyłącznie przez tę ikonę. **Zapisz** zatwierdza zmiany we wszystkich czterech zakładkach. Zamknięcie okna krzyżykiem porzuca niezapisane zmiany.

1. Włącz **Chroń aplikację PIN-em**, wpisz od 6 do 12 cyfr i powtórz kod. To lokalny PIN aplikacji. Po przejściu do tła ProxBoard zablokuje dostęp do panelu. Możesz też wybrać **☰ → Zablokuj aplikację**. Utrata PIN-u może wymagać wyczyszczenia danych aplikacji w Androidzie, łącznie z lokalnymi ustawieniami i zapamiętaną sesją.
2. Jeśli masz skonfigurowaną obsługiwaną biometrię, możesz zaznaczyć **Odblokuj biometrią**. Na Androidzie 8 służy do tego czytnik odcisków palców. Na nowszych urządzeniach aplikacja używa okna systemowego. PIN działa również bez czytnika. Po zmianie zapisanych odcisków może być konieczne wyłączenie i ponowne włączenie biometrii w ProxBoard.
3. Aby wrócić do sesji po zamknięciu aplikacji, zaznacz **Zapamiętaj sesję PVE**. Po odblokowaniu ProxBoard sprawdzi bilet na serwerze. Jeśli sesja wygasła lub serwer ją odrzucił, zaloguj się ponownie. **Wyloguj się** usuwa zapisany bilet i wyłącza jego zapamiętywanie.
4. Na tablecie ściennym zaznacz **Włącz kiosk po zapisaniu**. Panel pozostaje na pełnym ekranie i blokuje wygaszanie. Dostępne są odczyty, szczegóły gości, odświeżanie i wybór węzła. Aplikacja blokuje edycję i polecenia zarządzania. Wyjdź przez **kłódkę** w prawym górnym rogu i użyj PIN-u lub biometrii. Po zamknięciu procesu aplikacja wymaga odblokowania.
5. Możesz dodatkowo poprosić Androida o przypięcie ekranu. System może wymagać potwierdzenia lub włączenia funkcji w ustawieniach urządzenia. Sam tryb podglądu w ProxBoard pozwala przechodzić do innych aplikacji. Na współdzielonym tablecie korzystaj z konta PVE tylko do odczytu.

## Alerty i usługi

Wybierz **cztery kwadraty → Alerty → Monitoruj klaster i usługi**. Zapisz zmiany. Dzwonek otwiera **Centrum alertów** ze stanem usług i historią 50 ostatnich zdarzeń. **Sprawdź teraz** wymusza odczyt. Reguły i historia są powiązane z adresem PVE i kontem na tym urządzeniu.

- **Klaster** jest sprawdzany podczas odświeżania widocznego panelu, również w kiosku. Aplikacja zgłasza utratę połączenia z API, niedostępne węzły i opcjonalnie niedziałające CT i VM oznaczone gwiazdką. Wybór pojedynczego węzła i filtry nie ograniczają monitoringu.
- **Progi** dotyczą obciążenia CPU, zajętości RAM każdego węzła i zajętości magazynów. Domyślnie wynoszą 90%. Wpisz 0, aby wyłączyć wybrany próg. Współdzielony magazyn o tym samym identyfikatorze jest liczony raz.
- **Usługi** dodawaj przyciskiem **+ Dodaj usługę**. Podaj unikalną nazwę i adres. Możesz zapisać maksymalnie osiem usług i wybrać odstęp 30 sekund, minutę lub pięć minut. Pomiary pokazują czas odpowiedzi z urządzenia.
- **HTTPS** wykonuje GET, np. `https://serwer.example.org/health`. Kody 200–399 oznaczają dostępność. Aplikacja nie podąża za przekierowaniami. Wymaga certyfikatu zaufanego przez Androida i nie korzysta z wyjątków TLS zapisanych dla PVE. Używaj adresów przeznaczonych do sprawdzania dostępności, bez loginów, haseł i tokenów.
- **TCP** otwiera i zamyka połączenie, np. `tcp://192.0.2.10:443`. Otwarty port potwierdza przyjęcie połączenia. Poprawność działania aplikacji zweryfikujesz dokładniej przez dedykowany adres HTTPS.
- **Powiadomienia** są opcjonalne. Alarm powstaje po 1, 2 lub 3 kolejnych błędach (domyślnie 2). Jeden poprawny odczyt kończy alarm. W powiadomieniu widać liczby zmian. Szczegóły są w aplikacji.
- **Testy w tle** dotyczą tylko zapisanych usług HTTPS i TCP. Android planuje je co około 15 minut, ale może je opóźniać. Wylogowanie zatrzymuje zadanie. Po ponownym uruchomieniu urządzenia otwórz panel, aby wznowić harmonogram. Testy z urządzenia poza siecią lokalną mogą zgłaszać niedostępność usług w LAN.

![Centrum alertów z przykładowym progiem CPU i pomiarem usługi TCP](docs/alerty.png)

*Na ilustracji testowy próg CPU wynosi 20%. W ustawieniach początkowych próg to 90%.*

## Wyszukiwanie i personalizacja

- **Wyszukiwarka** nad kafelkami CT i VM działa od razu. Wpisz fragment nazwy, ID, nazwę węzła, tag PVE lub kategorię. Możesz połączyć kilka słów, np. `atlas CT 101`. Wielkość liter i polskie znaki nie mają znaczenia.
- **Gwiazdka na kafelku** dodaje lub usuwa pozycję z ulubionych. Gwiazdka obok wyszukiwarki pokazuje tylko ulubione.
- **Suwaki obok wyszukiwarki** otwierają sortowanie i filtry. Wybierz CT lub VM, stan i kategorię. Możesz przypiąć ulubione na początku każdej grupy. Jawny wybór wyłączonych maszyn pozwala je zobaczyć także przy włączonym ukrywaniu. Wyszukiwanie i filtry dotyczą tylko listy gości. Zmiana widoku je czyści.
- **Kolejność ręczna** działa po wybraniu **Ręcznie → Zastosuj**. Przytrzymaj kafelek i przeciągnij go na inny lub dotknij ikony usługi i wpisz pozycję. Przy aktywnym filtrze przesuwasz tylko widoczne pozycje. Wybranie innej metody sortowania przywraca ustawienia grupowania i pierwszeństwa ulubionych.
- **Ikona usługi** otwiera edycję kafelka. Nadaj kategorię, wybierz obraz z urządzenia lub przywróć automatyczną ikonę. Dotknięcie nazwy albo parametrów nadal prowadzi do szczegółów maszyny. Zwykłe przytrzymanie kafelka poza trybem ręcznym także otwiera edycję.
- **Ustawienia** otwiera wyłącznie ikona czterech kwadratów w prawym górnym rogu panelu. Przełączaj się między zakładkami **Ogólne** i **Personalizacja** bez utraty zmian. **Zapisz** zatwierdza zmiany we wszystkich zakładkach. **×** zamyka okno bez zapisu. W menu **☰** znajdziesz wybór widoku, aktualizacje i wylogowanie.
- W zakładce **Personalizacja** ustawisz wygląd kafelków. Wybierz mały, średni lub duży rozmiar oraz widoczne odczyty CPU, wykres CPU, RAM, dysk i czas pracy. W tej samej sekcji zmienisz tło na czarne (AMOLED) i akcent na kolor z palety, własny kod HEX albo kolor systemowy Material You (Android 12+).
- **Na telefonie** dotknięcie nagłówka węzłów zwija ich listę, żeby szybciej przejść do wyszukiwarki.

ProxBoard zapamiętuje układ i sortowanie oddzielnie dla klastra i każdego węzła. Ulubione, ikony i kategorie są wspólne dla tych widoków w ramach jednego adresu PVE i konta na urządzeniu. Rozpoznawanie kafelka opiera się na typie i ID. Po zmianie maszyny pod tym samym ID poza aplikacją sprawdź jej lokalne oznaczenia. Usunięcie potwierdzone w aplikacji czyści oznaczenia. Kolory dotyczą całej aplikacji.

![Układ kompaktowy i własny kolor akcentu](docs/kompaktowy.png)

![Sortowanie i filtry](docs/sortowanie.png)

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

### Dalsze propozycje

Zakres, kolejność i terminy mogą się zmienić.

| Wersja | Kierunek rozwoju |
| --- | --- |
| 3.1.0 | Agent do zbierania danych sprzętowych i zaawansowane statystyki |
| 3.2.0 | Monitorowanie zużycia energii i integracja z Home Assistant |
| 3.3.0 | Interaktywna mapa infrastruktury |
| 4.0.0 | Zarządzanie Dockerem i asystent klastra |

## Instalacja

1. Pobierz [ProxBoard-2.2.0.apk](https://github.com/OjciecGryzoniusz/ProxBoard/releases/download/v2.2.0/ProxBoard-2.2.0.apk) z sekcji **Assets** w [GitHub Releases](https://github.com/OjciecGryzoniusz/ProxBoard/releases). Archiwa „Source code” zawierają kod do samodzielnej kompilacji.
2. Otwórz APK na urządzeniu z Androidem 8.0 lub nowszym i potwierdź instalację. Jeśli masz już wersję 1.0.0, 2.0.0 lub 2.1.0 z tego projektu, możesz ją zaktualizować bez odinstalowywania.
3. Wybierz język, połącz się z serwerem i otwórz menu **☰** w lewym dolnym rogu.

[Podpisane wydanie 2.2.0 (build 8)](https://github.com/OjciecGryzoniusz/ProxBoard/releases/tag/v2.2.0) · [Suma SHA-256](https://github.com/OjciecGryzoniusz/ProxBoard/releases/download/v2.2.0/ProxBoard-2.2.0.apk.sha256)

## Pierwsze połączenie

1. Połącz urządzenie z siecią, w której działa panel Proxmox VE.
2. Wpisz adres panelu i wybierz **Połącz**. Samo IP, np. `192.0.2.10`, oznacza port 8006. Dla domeny za reverse proxy podaj np. `https://pve.example.org`. Bezpośrednie połączenie z PVE po domenie zwykle wymaga dopisania `:8006`. Pełny adres HTTPS zachowuje port jak w przeglądarce.
3. Jeżeli Android nie ufa certyfikatowi, porównaj **cały odcisk SHA-256** z odciskiem z zaufanej konsoli serwera lub panelu certyfikatów. Przy rozbieżności anuluj połączenie. ProxBoard zapisuje potwierdzony odcisk tylko dla danej nazwy lub IP i portu. Po wymianie certyfikatu zweryfikuj nowy odcisk przed usunięciem starego.
4. Podaj login i hasło. Wybierz domenę logowania pobraną z serwera albo użyj pełnego loginu, np. `monitor@pve`. Pełny login ma pierwszeństwo. Aplikacja obsługuje drugi krok TOTP. Logowanie przez przeglądarkowy SSO i klucze WebAuthn nie jest obsługiwane.
5. Otwórz menu **☰** w lewym dolnym rogu. **Cały klaster** pokazuje wszystkie widoczne węzły. Wybór pojedynczego węzła filtruje podsumowanie, magazyny, VM i CT.

Do monitorowania najlepiej użyć osobnego konta z uprawnieniami odczytu. Widoczność zasobów zależy od ACL Proxmoxa, w szczególności `Sys.Audit`, `VM.Audit` i `Datastore.Audit`. Dodatkowe dane, np. z agenta gościa, mogą wymagać osobnych uprawnień.

## Co pokazuje panel

- Lista węzłów powstaje z rekordów typu `node` z `/api2/json/cluster/resources`. Odświeża się po zalogowaniu i podczas pracy. Usunięcie wybranego węzła przywraca widok całego klastra. Węzły offline pozostają na liście, jeśli API je raportuje.
- Podsumowanie liczy CPU z wagą liczby wątków, sumuje RAM aktywnych węzłów i uwzględnia dostępne magazyny. Współdzielony magazyn o tym samym identyfikatorze jest liczony raz. Różne identyfikatory wskazujące ten sam nośnik mogą zawyżać sumę.
- Dotknij kafelka, by sprawdzić konfigurację, czas pracy, dyski, sieć i historię CPU oraz RAM z RRD. Mały wykres CPU na kafelku zbiera do 60 ostatnich odczytów w trakcie sesji. Historia w oknie szczegółów pochodzi z serwera.
- Przy VM kafelek pokazuje pojemność dysku startowego. Zużycie systemów plików w zakładce **Dyski** zależy od działającego QEMU Guest Agent i dostępnych danych. Przy CT pasek pokazuje główny system plików. Dodatkowe punkty montowania mogą nie raportować wolnego miejsca.
- Dla węzła sekcja magazynów pokazuje wykorzystanie i wolne miejsce. Nośniki fizyczne są osobną listą z modelem, pojemnością i stanem, o ile serwer udostępnia te dane.
- W ustawieniach można wybrać odświeżanie co 5, 10, 20, 30 lub 60 sekund, pełny ekran, blokadę wygaszania, ikony usług oraz ukrycie zatrzymanych VM i CT. Po przejściu do tła cykliczne pobieranie zasobów PVE jest wstrzymywane.

## Wybór języka

Przy pierwszym uruchomieniu lub po aktualizacji z wersji bez wyboru języka wybierz **Polski** lub **English**. Wybór pozostaje na urządzeniu po zamknięciu aplikacji. Język możesz też zmienić na ekranie logowania i w panelu przez **Cztery kwadraty → Ogólne → Język aplikacji → Zapisz**. Aktywna sesja PVE i wybrany węzeł pozostają bez zmian. Nazwy zasobów, notatki z PVE i treść opisu wydania z GitHuba zachowują oryginalną pisownię.

To switch to English, choose **English** on the first screen or tap the four squares in the top right of the dashboard and choose **Ogólne → Język aplikacji → English → Zapisz**. After signing in, tap a guest tile and choose **Manage CT** or **Manage VM**. To configure a server, tap its tile and select **Node settings**.

[Wybór języka](docs/jezyk.png) · [Ustawienia aplikacji](docs/ustawienia.png) · [Panel w języku angielskim](docs/english.png)

## Zarządzanie CT i VM

Dotknij kafelka kontenera lub maszyny, a następnie **Zarządzaj CT** albo **Zarządzaj VM**. Na ekranie potwierdzenia sprawdź nazwę, ID i węzeł. Najpierw przetestuj operacje na jednorazowym gościu. Przy zmianach dysku sprawdź miejsce w magazynie i kopię zapasową.

![Zarządzanie kontenerem w ProxBoard](docs/zarzadzanie.png)

| Funkcja | Zachowanie |
| --- | --- |
| Start, Wyłącz, Restart | Start uruchamia wyłączonego gościa. Wyłącz i Restart proszą system o zamknięcie. Aplikacja nie przechodzi sama do wymuszonego zatrzymania. |
| Wstrzymaj, Wznów | VM można wstrzymać w RAM i wznowić. Funkcja LXC jest eksperymentalna i wymaga obsługi zapisu stanu na węźle. Zapisany CT może być oznaczony jako wyłączony. Wybierz wtedy Wznów. |
| Wymuś stop, Twardy reset | Ryzyko utraty danych. Dla VM aplikacja korzysta z polecenia reset. Dla CT czeka na pomyślny wynik zatrzymania, sprawdza jeszcze raz stan i konfigurację, po czym wysyła start. Twardy reset CT zarządzanego przez HA jest zablokowany. |
| Procesor i pamięć | Zmień RAM w MiB, liczbę rdzeni, łączny limit czasu CPU i swap CT. W VM liczba rdzeni dotyczy jednego gniazda. Limit CPU równy 0 wyłącza ograniczenie, a 1,5 oznacza łączną moc półtora rdzenia. W CT puste pole liczby rdzeni usuwa ograniczenie liczby rdzeni. |
| Dyski i przestrzeń | Powiększ wolumen zarządzany przez PVE lub dodaj kolejny. Podaj docelowy rozmiar w GiB. Przykładowo, aby przejść z 8 do 12 GiB, wpisz 12. Edytor nie pozwala usuwać ani zmniejszać pojedynczych dysków. |

Edycja dysków obejmuje `rootfs` i zarządzane punkty montowania CT oraz dyski VM typu SCSI, VirtIO, SATA i IDE ze znanym rozmiarem. Aplikacja pomija m.in. napędy CD, Cloud-Init i katalogi hosta. Nowy wolumen CT montuje w pustym katalogu wskazanym przez użytkownika, np. `/mnt/dane`. Sprawdź wcześniej, czy katalog jest pusty. Montowanie przesłoni istniejące pliki. Sprawdź też ustawienia kopii zapasowych dodatkowych wolumenów. Nowy dysk VM używa pierwszego wolnego portu SCSI. Po powiększeniu dysku VM może być konieczne rozszerzenie partycji i systemu plików w gościu.

Przed zapisem aplikacja ponownie pobiera konfigurację i stan. Zmiany konfiguracji i powiększenie dysku zawierają wersję konfiguracji (`digest`). Po rozpoczęciu operacji zamknięcie okna nie anuluje jej w PVE. Wynik pojawi się na panelu, dopóki sesja i proces aplikacji pozostają aktywne. Gdy połączenie zostanie przerwane, sprawdź stan i dziennik zadań w Proxmoxie przed ponowieniem. Twardy reset CT może w takiej sytuacji pozostawić wyłączony kontener. Niektóre zmiany sprzętu zaczynają działać po restarcie gościa.

## Ustawienia kontenerów, maszyn i węzłów

W oknie zarządzania gościem wybierz **Więcej ustawień**. Ustawienia zapisujesz osobno dla każdej sekcji. Przed potwierdzeniem zobaczysz, które wartości ulegną zmianie.

- **CT i VM** pozwalają zmienić nazwę, etykiety, notatki, autostart, kolejność i opóźnienie startu, czas oczekiwania na zamknięcie oraz ochronę przed usunięciem. Wyłączenie ochrony wymaga dodatkowego potwierdzenia.
- **CT** pozwalają też ustawić DNS i domeny wyszukiwania. Dla każdej istniejącej karty można zmienić most, tryb IPv4 (DHCP, manualny lub adres z prefiksem), bramę, VLAN oraz przełącznik zapory. Pozostałe właściwości, w tym MAC i ustawienia IPv6, pozostają bez zmian.
- **Węzeł** wybierasz przez jego kafelek i **Ustawienia węzła**. Dostępne są notatki, opóźnienie autostartu gości, docelowe wykorzystanie RAM przez mechanizm ballooning w obsługiwanych wersjach PVE, adres MAC dla Wake-on-LAN, DNS i strefa czasowa. Zmiana dotyczy wyłącznie wskazanego węzła, również w widoku całego klastra. Błędne ustawienia DNS mogą zakłócić pracę wielu usług.

Przed zapisem aplikacja ponownie odczytuje edytowaną sekcję. Jeżeli od otwarcia formularza ktoś ją zmienił, otwórz ustawienia ponownie i sprawdź wartości. Polecenia DNS i strefy czasowej nie oferują blokady wersji. Unikaj równoczesnej edycji z innego urządzenia.

[Więcej ustawień CT](docs/opcje-ct.png) · [Opcje węzła](docs/wezel.png)

## Usuwanie CT i VM

**Usunięcie gościa jest trwałe.** Obejmuje jego wolumeny zarządzane przez PVE, migawki, uprawnienia i reguły zapory. Sprawdź kopię zapasową oraz nazwę węzła. Aplikacja nie tworzy kopii przed usunięciem.

1. Wyłącz gościa. Jeśli kafelek zniknie, wyłącz ukrywanie zatrzymanych VM i CT w ustawieniach aplikacji. Otwórz **Zarządzaj CT** albo **Zarządzaj VM**.
2. Przewiń do przycisku **Usuń CT** albo **Usuń VM**. Usuwanie jest zablokowane, jeśli CT lub VM działa, ma aktywną blokadę lub ochronę przed usunięciem albo podlega zarządzaniu przez HA. Aplikacja pomija szablony. Nie zatrzymuje automatycznie działającego gościa i nie wyłącza ochrony w trakcie usuwania.
3. Sprawdź węzeł oraz nazwę i numer w nagłówku. Wpisz numer w polu **ID CT** lub **ID VM**. W polu **Nazwa CT** lub **Nazwa VM** przepisz nazwę z nagłówka. Zaznacz potwierdzenie ryzyka i zatwierdź usunięcie. Do tego momentu możesz anulować.
4. Aplikacja ponownie sprawdzi stan i wersję konfiguracji przed wysłaniem pojedynczego żądania DELETE. PVE nie przyjmuje parametru `digest` dla tej operacji. Po wysłaniu trzeba poczekać na wynik zadania. Przy utracie połączenia sprawdź dziennik PVE przed podjęciem dalszych działań.

ProxBoard nie wysyła parametrów `force`, `skiplock`, `purge` ani `destroy-unreferenced-disks`. Sprawdź pozostałe wpisy z tym ID w zadaniach klastra, zanim ponownie wykorzystasz numer.

[Usuwanie CT](docs/usuwanie.png) · [Usuwanie VM](docs/usuwanie-vm.png)

## Tworzenie CT i VM

[Podgląd edycji zasobów](docs/zasoby.png) · [Kreator LXC](docs/kreator-lxc.png) · [Kreator VM](docs/kreator-vm.png)

1. Wybierz **+ Utwórz** w panelu lub otwórz kafelek węzła i wybierz **+ Utwórz CT lub VM**. Wybierz typ i węzeł online. Aplikacja pobiera z PVE wolne ID, magazyny, dostępne pliki oraz aktywne mosty. Przy zmianie typu zachowuje wybrany węzeł.
2. Ustaw nazwę, ID, CPU, RAM, rozmiar dysku i magazyn. Wybierz most albo opcję bez karty sieciowej.
3. Dla CT wybierz dostępny szablon LXC i podaj hasło roota nowego kontenera. Powstanie nieuprzywilejowany kontener z DHCP po podłączeniu do mostu. Jeśli brakuje szablonu, pobierz go wcześniej w PVE do magazynu typu `vztmpl`.
4. Dla VM kreator przygotuje maszynę Linux x86-64 z dyskiem SCSI i opcjonalną kartą VirtIO. Wybierz ISO z magazynu albo utwórz pustą VM i podłącz obraz później. System zainstaluj przez konsolę PVE.
5. Sprawdź podsumowanie i potwierdź. Nowy gość pozostanie wyłączony. Jeśli w ustawieniach ukrywasz zatrzymanych gości, wyłącz filtr, aby zobaczyć kafelek.

## Uprawnienia i logowanie

Widoczność i dozwolone działania określa Proxmox. Konto używane na ogólnodostępnym ekranie do monitorowania może zachować wyłącznie uprawnienia odczytu. Do zarządzania używaj konta z uprawnieniami tylko do potrzebnych zasobów. Przykładowe uprawnienia to `VM.PowerMgmt`, `VM.Config.CPU`, `VM.Config.Memory` i `VM.Config.Disk`. Przy tworzeniu i przydzielaniu miejsca potrzebne mogą być m.in. `VM.Allocate`, `Datastore.AllocateSpace` oraz odpowiednie prawa do szablonu i sieci. Zakres zależy od konfiguracji i wersji PVE. Aplikacja nie nadaje uprawnień, nie omija blokad i nie zmienia polityki HA.

Przy usuwaniu PVE sprawdza prawo `VM.Allocate` do danego gościa. Do edycji opcji lub sieci mogą być potrzebne m.in. `VM.Config.Options` i `VM.Config.Network`. Dla ustawień węzła serwer sprawdza `Sys.Audit` lub `Sys.Modify`. Zależnie od sekcji sprawdzenie dotyczy wybranego węzła albo ścieżki głównej `/`. Nie nadawaj szerszych uprawnień kontu używanemu tylko do wyświetlania danych.

## Aktualizacje

1. Otwórz **Aktualizacje** na ekranie połączenia lub w menu ☰ w lewym dolnym rogu panelu. Do sprawdzenia wersji potrzebny jest internet. Możesz to zrobić bez logowania do PVE.
2. Sprawdź aktualną i najnowszą wersję oraz opis zmian. Przez pięć minut aplikacja może korzystać z ostatniego odczytu. Przycisk **Sprawdź teraz** wymusza ponowne pobranie danych.
3. Gdy pojawi się nowsze stabilne wydanie, wybierz **Pobierz APK**. Otwórz plik pobrany w przeglądarce i potwierdź aktualizację w Androidzie. Aktualizator porównuje numery publicznych wydań, np. 1.0.0 i 2.0.0.

Opcja **Sprawdzaj raz dziennie** jest domyślnie wyłączona. Działa, gdy aplikacja jest na ekranie. Po błędzie sprawdzanie może zostać ponowione po godzinie. O nowym wydaniu informuje oznaczenie przy menu. ProxBoard wysyła zapytanie do publicznego API GitHuba bez danych logowania i adresu Proxmoxa. Ostatni pomyślny odczyt jest zapisywany na urządzeniu. Brak internetu nie blokuje monitorowania sieci lokalnej.

## Dane i prywatność

Hasło logowania jest wysyłane do `/access/ticket` w treści POST. Hasło roota nowego CT trafia do PVE w treści żądania utworzenia CT i nie jest zapisywane w preferencjach, adresach URL ani w podsumowaniu. Domyślnie bilet sesji i token CSRF pozostają w pamięci procesu. Po 70 minutach aplikacja próbuje odnowić bilet podczas odświeżania. Po włączeniu zapamiętywania zapisuje zaszyfrowaną sesję (AES-GCM, klucz w Android Keystore). Przywrócenie wymaga lokalnego odblokowania. Po wylogowaniu aplikacja usuwa bilet. Weryfikacja PIN-u wykorzystuje HMAC z kluczem z Android Keystore. Po pięciu błędnych próbach kolejne próby wymagają odczekania. Nazwy i adresy usług oraz historia alertów są przechowywane lokalnie w prywatnych danych aplikacji. Na urządzeniu pozostają ostatni adres, zatwierdzone odciski, preferencje i pamięć podręczna ikon. Przekierowania HTTP są wyłączone. Adres panelu musi udostępniać API pod ścieżką `/api2/json`.

Wybrane ręcznie ikony są zapisywane jako miniatury w prywatnym katalogu aplikacji. ProxBoard otwiera systemowy wybór pliku i odczytuje wybrany obraz. Kategorie, kolejność i ulubione zapisuje na tym urządzeniu. Zmiany wyglądu nie modyfikują konfiguracji PVE.

Nazwy usług są dopasowywane lokalnie. Pobieranie katalogu i ikon wykorzystuje oddzielne zapytania do jsDelivr bez biletu Proxmoxa. Dostawca ikon widzi identyfikator pobranej usługi. Jeśli nie ma dostępu do internetu lub nazwa jest nierozpoznana, panel korzysta z pamięci podręcznej albo wyświetla symbol typu maszyny.

Ikony projektów pochodzą z [selfh.st/icons](https://selfh.st/icons/) na licencji [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Znaki należą do ich właścicieli. ProxBoard jest niezależnym projektem.

## Budowanie

Projekt używa Javy, natywnych widoków Androida i API 26–35. Kod aplikacji nie ma zewnętrznych bibliotek wykonawczych. Otwórz projekt w Android Studio lub użyj Gradle 8.9 z JDK 17 i Android SDK 35.

```sh
gradle :app:assembleDebug
```

Dostępna jest również ścieżka offline dla systemu Linux z JDK 17+, Android SDK Platform 35, Build Tools 35.0.0 oraz narzędziem `zip`. Szybkie testy korzystają też z Pythona 3.9 lub nowszego. Ustaw `ANDROID_HOME` na katalog swojego SDK.

```sh
bash tools/check.sh
bash tools/build-apk.sh
```

Druga komenda tworzy plik `build/local/ProxBoard-2.2.0.apk`. Numer i kod wersji pobiera z `app/build.gradle`. Domyślnie skrypt tworzy lokalny klucz do testów. Własny build z innym podpisem będzie wymagał odinstalowania oficjalnej aplikacji.

## Publikacja wydania przez opiekuna projektu

Publikację uruchamia zmiana pliku `.github/apk.sha` na gałęzi `main`. Lokalna kompilacja i testy nie uruchamiają publikacji.

1. Zwiększ `versionCode` i `versionName` w `app/build.gradle`. Uzupełnij `docs/zmiany.md` oraz odnośnik do wydania w README.
2. Podpisz APK dotychczasowym kluczem projektu. Skrypt obsługuje zmienne środowiskowe `PROXBOARD_KEYSTORE` (bezwzględna ścieżka do magazynu z jednym kluczem) i `PROXBOARD_PASSWORD` (hasło magazynu i klucza). Przechowuj je poza repozytorium.
3. Przetestuj aktualizację. Użyj GitHub CLI z dostępem do repozytorium i uruchom poniższe polecenia w katalogu projektu. Wskaż bieżący podpisany plik APK. Na gałęzi z kodem zapiszesz nazwę, identyfikator i sumę kontrolną pliku. Klucz oraz hasło pozostają na komputerze.

```sh
apk=build/local/ProxBoard-2.2.0.apk
blob=$(base64 < "$apk" | tr -d '\n' | gh api repos/OjciecGryzoniusz/ProxBoard/git/blobs -f encoding=base64 -F content=@- --jq .sha)
test -n "$blob" && printf '%s %s %s\n' "$blob" "$(shasum -a 256 "$apk" | cut -d' ' -f1)" "$(basename "$apk")" > .github/apk.sha
```

Po zapisaniu zmian w kodzie i w `.github/apk.sha` na gałęzi `main` GitHub Actions pobierze wskazany pakiet, uruchomi testy i sprawdzi sumę, podpis, identyfikator aplikacji oraz wersję. W zakładce **Releases** pojawi się wydanie `vX.Y.Z` z plikami `ProxBoard-X.Y.Z.apk` i `ProxBoard-X.Y.Z.apk.sha256`. Aplikacja rozpoznaje ten format i sprawdza adres pobierania w repozytorium projektu.

## Testy bez prawdziwego klastra

### Pełna ścieżka w interfejsie Androida

Do automatycznego testu potrzebny jest odblokowany, pusty emulator tabletu w poziomie o szerokości co najmniej 740 dp, np. 1280 × 800 mdpi. Skrypt wymaga ADB, JDK, SDK, OpenSSL, Pythona 3.9+, wolnego portu 8006 na komputerze i braku istniejącej instalacji ProxBoard na emulatorze. Zastąp identyfikator tym z `adb devices`.

```sh
bash tools/check-emulator.sh emulator-5554
```

Test ochrony i alertów sprawdza kiosk, błędny PIN, odtworzenie sesji po ponownym uruchomieniu, usunięcie biletu po wylogowaniu, awarię i powrót do normy. Skrypt tworzy tymczasową kompilację i oddzielny pakiet testów, uruchamia lokalny symulator HTTPS, konfiguruje przekierowanie ADB i sprawdza m.in. uwierzytelnienie, anulowanie, edycję, zasilanie, odmowy zapisu oraz utworzenie CT i VM na różnych węzłach. Ostatni przebieg sprawdza ścieżkę do ustawień, przełączanie zakładek, anulowanie zmian, wyszukiwanie, ulubione, kategorie, rozdzielenie kont, filtry, sortowanie, ręczne pozycje, osobne układy węzłów i zmianę języka podczas sesji. Następnie sprawdza ustawienia węzła i kontenera, blokady usuwania, błędy zadań oraz usunięcie VM i CT na symulatorze. Skrypt porównuje zapisane żądania z oczekiwaną listą. Po zakończeniu usuwa z emulatora zainstalowane przez siebie pakiety testowe i przekierowanie. Właściwy APK nie zawiera symulatora ani testowych danych logowania.

### Test usług na komputerze

Polecenie `python3 -B tools/check-health.py` uruchamia lokalny serwer TLS na wolnym porcie interfejsu zwrotnego i sprawdza klienta HTTPS i TCP. Wymaga Pythona 3.9+, JDK, OpenSSL i narzędzia `keytool`. Certyfikat i testowy magazyn zaufania istnieją tylko w katalogu tymczasowym. Test sprawdza odrzucanie niezaufanego certyfikatu, sześć kodów HTTP, brak automatycznych przekierowań i brak nagłówków uwierzytelniających PVE.

### Szybkie testy logiki i ręczne próby

`tools/check.sh` sprawdza m.in. reguły PIN-u, limity prób, progi i przejścia między stanami alertów, analizę adresów usług, porównywanie wersji, adresy APK, harmonogram aktualizacji, domeny logowania, dopasowanie ikon, filtrowanie, agregację, walidację operacji, rozpoznawanie dysków, parametry żądań, ograniczenia zasobów i tworzenie gości. Porównuje też klucze tłumaczeń, sprawdza dostępność tekstów w obu językach, scalanie parametrów sieci, edycję opcji węzła i warunki usunięcia. Dodatkowo można uruchomić symulator API w Pythonie 3.9+ na komputerze z emulatorem lub urządzeniem testowym z ADB. Dane przykładowe są wyłącznie w narzędziach testowych poza aplikacją.

```sh
mkdir -p build
openssl req -x509 -nodes -newkey rsa:2048 -days 1 -subj '/CN=localhost' \
  -keyout build/test.key -out build/test.crt
openssl x509 -in build/test.crt -noout -fingerprint -sha256
adb reverse tcp:8006 tcp:8006
python3 -B tools/mock_pve.py --cert build/test.crt --key build/test.key
```

Na urządzeniu testowym wpisz `127.0.0.1`, porównaj odcisk i zaloguj się testowym kontem `viewer` z hasłem `demo`. Symulator nasłuchuje wyłącznie na lokalnym interfejsie komputera. Zmiany i zadania istnieją tylko w pamięci symulatora. Używaj fikcyjnych danych. W drugim terminalu można zmieniać odpowiedzi.

| Polecenie | Oczekiwany efekt |
| --- | --- |
| `echo add > build/fixture-mode` | Trzeci węzeł pojawia się po odświeżeniu. |
| `echo remove > build/fixture-mode` | Zostaje jeden węzeł. Filtr usuniętego węzła się zeruje. |
| `echo down > build/fixture-mode` | Błąd 503 z czasem ostatniego odczytu. |
| `echo expired > build/fixture-mode` | Błąd 401 i powrót do logowania. |
| `echo totp > build/fixture-mode` | Przy kolejnym logowaniu symulator oczekuje kodu `123456`. |
| `echo denied > build/fixture-mode` | Próby zapisu kończą się kodem 403. |
| `echo changed > build/fixture-mode` | Zmiana konfiguracji zwraca konflikt 409. |
| `echo stale > build/fixture-mode` | Zmiana wersji konfiguracji. Włącz po wczytaniu gościa, przed potwierdzeniem. |
| `echo failstop > build/fixture-mode` | Zadanie stop kończy się błędem. Twardy reset CT nie może wysłać startu. |
| `echo locked > build/fixture-mode` | Blokada podczas kopii zapasowej uniemożliwia sterowanie. |
| `echo ha > build/fixture-mode` | Twardy reset CT znika z listy działań po odświeżeniu gościa. |
| `echo protected > build/fixture-mode` | Aktywna ochrona przed usunięciem. |
| `echo running > build/fixture-mode` | Po otwarciu potwierdzenia symuluje ponowne uruchomienie gościa. |
| `echo faildelete > build/fixture-mode` | Zadanie usunięcia kończy się błędem, a gość zostaje na liście. |
| `echo empty > build/fixture-mode` | Brak szablonów i ISO w magazynach. |
| `echo nocsrf > build/fixture-mode` | Po ponownym zalogowaniu odczyt działa, a zapis jest blokowany przed wysłaniem. |
| `echo normal > build/fixture-mode` | Powrót do dwóch węzłów. |

Po teście zatrzymaj symulator i wykonaj `adb reverse --remove tcp:8006`. Przed korzystaniem na stałe porównaj odczyty z panelem swojej wersji Proxmoxa.
