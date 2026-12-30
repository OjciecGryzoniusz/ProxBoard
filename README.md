# ProxBoard

Polski panel do monitorowania Proxmox VE na urządzeniu z Androidem 8.0 lub nowszym.

**[Pobierz ProxBoard 1.0.0 na Androida](https://github.com/OjciecGryzoniusz/ProxBoard/releases/download/v1.0.0/ProxBoard-1.0.0.apk)** · [Wszystkie wydania i sumy kontrolne](https://github.com/OjciecGryzoniusz/ProxBoard/releases)

![Widok klastra w ProxBoard na tablecie z Androidem 9](docs/panel.png)

*Zrzut z emulatora 1280 × 800. Nazwy i odczyty pochodzą z symulatora API, a ikony z testowej pamięci podręcznej. Aplikacja nie zawiera przykładowego klastra.*

## Pierwsze połączenie

1. Połącz urządzenie z siecią, w której działa panel Proxmox VE.
2. Wpisz adres panelu i wybierz **Połącz**. Samo IP, np. `192.0.2.10`, oznacza port 8006. Dla domeny za reverse proxy podaj np. `https://pve.example.org`. Bezpośrednie połączenie z PVE po domenie zwykle wymaga dopisania `:8006`. Pełny adres HTTPS zachowuje port jak w przeglądarce.
3. Jeżeli Android nie ufa certyfikatowi, porównaj **cały odcisk SHA-256** z odciskiem z zaufanej konsoli serwera lub panelu certyfikatów. Przy rozbieżności anuluj połączenie. ProxBoard zapisuje potwierdzony odcisk tylko dla danej nazwy lub IP i portu. Po wymianie certyfikatu zweryfikuj nowy odcisk przed usunięciem starego.
4. Podaj login i hasło. Wybierz domenę logowania pobraną z serwera albo użyj pełnego loginu, np. `monitor@pve`. Pełny login ma pierwszeństwo. Aplikacja obsługuje drugi krok TOTP. Logowanie przez przeglądarkowy SSO i klucze WebAuthn nie jest obsługiwane.
5. Otwórz żółte menu w lewym dolnym rogu. **Cały klaster** pokazuje wszystkie widoczne węzły. Wybór pojedynczego węzła filtruje podsumowanie, magazyny, VM i CT.

Do monitorowania najlepiej użyć osobnego konta z uprawnieniami odczytu. Widoczność zasobów zależy od ACL Proxmoxa, w szczególności `Sys.Audit`, `VM.Audit` i `Datastore.Audit`. Dodatkowe dane, np. z agenta gościa, mogą wymagać osobnych uprawnień. Aplikacja nie oferuje operacji zmieniających konfigurację ani stan maszyn.

## Co pokazuje panel

- Lista węzłów powstaje z rekordów typu `node` z `/api2/json/cluster/resources`. Odświeża się po zalogowaniu i podczas pracy. Usunięcie wybranego węzła przywraca widok całego klastra. Węzły offline pozostają na liście, jeśli API je raportuje.
- Podsumowanie liczy CPU z wagą liczby wątków, sumuje RAM aktywnych węzłów i uwzględnia dostępne magazyny. Współdzielony magazyn o tym samym identyfikatorze jest liczony raz. Różne identyfikatory wskazujące ten sam nośnik mogą zawyżać sumę.
- Dotknij kafelka, by sprawdzić konfigurację, czas pracy, dyski, sieć i historię CPU oraz RAM z RRD. Mały wykres CPU na kafelku zbiera do 60 ostatnich odczytów w trakcie sesji. Historia w oknie szczegółów pochodzi z serwera.
- Przy VM kafelek pokazuje pojemność dysku startowego. Zużycie systemów plików w zakładce **Dyski** zależy od działającego QEMU Guest Agent i dostępnych danych. Przy CT pasek pokazuje główny system plików. Dodatkowe punkty montowania mogą nie raportować wolnego miejsca.
- Dla węzła sekcja magazynów pokazuje wykorzystanie i wolne miejsce. Nośniki fizyczne są osobną listą z modelem, pojemnością i stanem, o ile serwer udostępnia te dane.
- W ustawieniach można wybrać odświeżanie co 5, 10, 20, 30 lub 60 sekund, pełny ekran, blokadę wygaszania, ikony usług oraz ukrycie zatrzymanych VM i CT. Po przejściu do tła pobieranie cykliczne jest wstrzymywane.

## Aktualizacje

1. Otwórz **Aktualizacje** na ekranie połączenia lub w menu ☰ w lewym dolnym rogu panelu. Do sprawdzenia wersji potrzebny jest internet. Możesz to zrobić bez logowania do PVE.
2. Sprawdź aktualną i najnowszą wersję oraz opis zmian. Przez pięć minut aplikacja może korzystać z ostatniego odczytu. Przycisk **Sprawdź teraz** wymusza ponowne pobranie danych.
3. Gdy pojawi się nowsze stabilne wydanie, wybierz **Pobierz APK**. Otwórz plik pobrany w przeglądarce i potwierdź aktualizację w Androidzie. Wersję 0.1.0 z poprzedniego testu można uaktualnić ręcznie plikiem z linku powyżej.

Opcja **Sprawdzaj raz dziennie** jest domyślnie wyłączona. Działa, gdy aplikacja jest na ekranie. Po błędzie sprawdzanie może zostać ponowione po godzinie. O nowym wydaniu informuje oznaczenie przy menu. ProxBoard wysyła zapytanie do publicznego API GitHuba bez danych logowania i adresu Proxmoxa. Ostatni pomyślny odczyt jest zapisywany na urządzeniu. Brak internetu nie blokuje monitorowania sieci lokalnej.

## Dane i prywatność

Hasło jest wysyłane do `/access/ticket` w treści POST. Aplikacja przechowuje bilet sesji w pamięci procesu, próbuje go odnowić po 70 minutach i usuwa go z pamięci aplikacji po wylogowaniu. Na urządzeniu pozostają ostatni adres, zatwierdzone odciski, preferencje i pamięć podręczna ikon. Przekierowania HTTP są wyłączone. Adres panelu musi udostępniać API pod ścieżką `/api2/json`.

Nazwy usług są dopasowywane lokalnie. Pobieranie katalogu i ikon wykorzystuje oddzielne zapytania do jsDelivr bez biletu Proxmoxa. Dostawca ikon widzi identyfikator pobranej usługi. Jeśli nie ma dostępu do internetu lub nazwa jest nierozpoznana, panel korzysta z pamięci podręcznej albo wyświetla symbol typu maszyny.

Ikony projektów pochodzą z [selfh.st/icons](https://selfh.st/icons/) na licencji [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Znaki należą do ich właścicieli. ProxBoard jest niezależnym projektem.

## Budowanie

Projekt używa Javy, natywnych widoków Androida i API 26–35. Kod aplikacji nie ma zewnętrznych bibliotek wykonawczych. Otwórz projekt w Android Studio lub użyj Gradle 8.9 z JDK 17 i Android SDK 35.

```sh
gradle :app:assembleDebug
```

Dostępna jest również ścieżka offline dla systemu Linux z JDK 17+, Android SDK Platform 35, Build Tools 35.0.0 oraz narzędziem `zip`. Ustaw `ANDROID_HOME` na katalog swojego SDK.

```sh
bash tools/check.sh
bash tools/build-apk.sh
```

Druga komenda tworzy plik `build/local/ProxBoard-1.0.0.apk`. Numer i kod wersji pobiera z `app/build.gradle`. Domyślnie skrypt tworzy lokalny klucz do testów. Własny build z innym podpisem będzie wymagał odinstalowania oficjalnej aplikacji.

## Publikacja wydania przez opiekuna projektu

1. Zwiększ `versionCode` i `versionName` w `app/build.gradle`. Uzupełnij `docs/zmiany.md` oraz odnośnik do wydania w README.
2. Podpisz APK dotychczasowym kluczem projektu. Skrypt obsługuje zmienne środowiskowe `PROXBOARD_KEYSTORE` (bezwzględna ścieżka do magazynu z jednym kluczem) i `PROXBOARD_PASSWORD` (hasło magazynu i klucza). Przechowuj je poza repozytorium.
3. Przetestuj aktualizację. Użyj GitHub CLI z dostępem do repozytorium i uruchom poniższe polecenia w katalogu projektu. Wskaż bieżący podpisany plik APK. Na gałęzi z kodem zapiszesz nazwę, identyfikator i sumę kontrolną pliku. Klucz oraz hasło pozostają na komputerze.

```sh
apk=build/local/ProxBoard-1.0.0.apk
blob=$(base64 < "$apk" | tr -d '\n' | gh api repos/OjciecGryzoniusz/ProxBoard/git/blobs -f encoding=base64 -F content=@- --jq .sha)
test -n "$blob" && printf '%s %s %s\n' "$blob" "$(shasum -a 256 "$apk" | cut -d' ' -f1)" "$(basename "$apk")" > .github/apk.sha
```

Po zapisaniu zmian w kodzie i w `.github/apk.sha` na gałęzi `main` GitHub Actions pobierze wskazany pakiet, uruchomi testy i sprawdzi sumę, podpis, identyfikator aplikacji oraz wersję. W zakładce **Releases** pojawi się wydanie `vX.Y.Z` z plikami `ProxBoard-X.Y.Z.apk` i `ProxBoard-X.Y.Z.apk.sha256`. Aplikacja rozpoznaje ten format i sprawdza adres pobierania w repozytorium projektu.

## Testy bez prawdziwego klastra

`tools/check.sh` sprawdza m.in. porównywanie wersji, adresy APK, harmonogram aktualizacji, domeny logowania, dopasowanie ikon, filtrowanie, agregację i formatowanie. Dodatkowo można uruchomić symulator API w Pythonie 3.9+ na komputerze z emulatorem lub urządzeniem testowym z ADB. Dane przykładowe są wyłącznie w narzędziach testowych poza aplikacją.

```sh
mkdir -p build
openssl req -x509 -nodes -newkey rsa:2048 -days 1 -subj '/CN=localhost' \
  -keyout build/test.key -out build/test.crt
openssl x509 -in build/test.crt -noout -fingerprint -sha256
adb reverse tcp:8006 tcp:8006
python3 tools/mock_pve.py --cert build/test.crt --key build/test.key
```

Na urządzeniu testowym wpisz `127.0.0.1`, porównaj odcisk i zaloguj się testowym kontem `viewer` z hasłem `demo`. Symulator nasłuchuje wyłącznie na lokalnym interfejsie komputera. W drugim terminalu można zmieniać odpowiedzi.

| Polecenie | Oczekiwany efekt |
| --- | --- |
| `echo add > build/fixture-mode` | Trzeci węzeł pojawia się po odświeżeniu. |
| `echo remove > build/fixture-mode` | Zostaje jeden węzeł. Filtr usuniętego węzła się zeruje. |
| `echo down > build/fixture-mode` | Błąd 503 z czasem ostatniego odczytu. |
| `echo expired > build/fixture-mode` | Błąd 401 i powrót do logowania. |
| `echo totp > build/fixture-mode` | Przy kolejnym logowaniu symulator oczekuje kodu `123456`. |
| `echo normal > build/fixture-mode` | Powrót do dwóch węzłów. |

Po teście zatrzymaj symulator i wykonaj `adb reverse --remove tcp:8006`. Przed korzystaniem na stałe porównaj odczyty z panelem swojej wersji Proxmoxa.
