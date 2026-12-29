# Every text of the app in every language, one line for each key, in the order of KEYS.
# After a change run gen.py: it writes the strings.xml files and the list of languages.
KEYS = ('app about theme widgets add language auto clear here follow weather bitcoin loading need tap near ask why open later '
        'hold mode dial pages gauges horizon w0 w1 w2 w3 w4 w5 w6 w7 w8 w9 t0 t1 t2 t3 t4 t5 t6 t7 t8 t9 crypto all search '
        'same none touch clock price choose pair placed own mine city type offline live').split()
T = {}
def add(tag, name, text): T[tag] = (name, text.strip('\n').split('\n'))

add('en', 'English', '''
Matte Clock
Clock, weather where you are and the price of a cryptocurrency
Theme
Widgets
Add
Language
Same as phone
Widget background transparency
Show weather where I am
Update location in the background
Weather
Bitcoin
Loading
Location needed
Tap here
Near you
Location in the background
To let the widget change the city as you travel, choose “%s” in the settings. Your location is rounded to about a kilometer and used only for the weather (Open-Meteo) and the name of the city.
Open
Not now
Touch and hold an empty spot on the home screen, then tap “Widgets”
Dark or light
Dial
Flip
Gauges
Horizon
Clear
Mostly clear
Partly cloudy
Overcast
Fog
Drizzle
Rain
Snow
Showers
Thunderstorm
Charcoal
Lagoon
Le Mans
Nord
Art Deco
Miami
Mocha
Budapest
Van Gogh
Matcha
Cryptocurrency
All
Search
Same as in the app
Nothing found
Open on tap
Clock
Price
Choose
Widget settings
On the home screen
Each widget can have its own coin, chart and city
My location
City
City name
No internet connection
Weather animation
''')
add('es', 'Español', '''
Reloj mate
Reloj, el clima donde estás y el precio de una criptomoneda
Tema
Widgets
Añadir
Idioma
Igual que el teléfono
Transparencia del fondo del widget
Mostrar el clima donde estoy
Actualizar la ubicación en segundo plano
Clima
Bitcoin
Cargando
Falta la ubicación
Toca aquí
Cerca de ti
Ubicación en segundo plano
Para que el widget cambie de ciudad cuando viajas, elige «%s» en los ajustes. La ubicación se redondea a un kilómetro aproximadamente y solo se usa para el clima (Open-Meteo) y el nombre de la ciudad.
Abrir
Ahora no
Mantén pulsado un espacio vacío de la pantalla de inicio y toca «Widgets»
Oscuro o claro
Esfera
Páginas
Instrumentos
Horizonte
Despejado
Casi despejado
Algo nublado
Nublado
Niebla
Llovizna
Lluvia
Nieve
Chubascos
Tormenta
Carbón
Laguna
Le Mans
Nord
Art déco
Miami
Moca
Budapest
Van Gogh
Matcha
Criptomoneda
Todas
Buscar
Igual que en la app
Sin resultados
Abrir al tocar
Reloj
Precio
Elegir
Ajustes del widget
En la pantalla de inicio
Cada widget puede tener su propia moneda, su propio gráfico y su propia ciudad
Mi ubicación
Ciudad
Nombre de la ciudad
Sin conexión a internet
Animación del clima
''')
add('ru', 'Русский', '''
Матовые часы
Часы, погода там, где вы сейчас, и курс криптовалюты
Тема
Виджеты
Добавить
Язык
Как в телефоне
Прозрачность фона виджета
Показать погоду там, где я
Обновлять место в фоне
Погода
Биткоин
Загружаю
Нужна геопозиция
Нажмите
Рядом с вами
Место в фоне
Чтобы виджет сам менял город, когда вы едете, выберите в настройках «%s». Место округляется примерно до километра и нужно только для погоды (Open-Meteo) и названия города.
Открыть
Не сейчас
Удерживайте пустое место на экране, затем нажмите «Виджеты»
Тёмный или светлый вид
Циферблат
Страницы
Приборы
Горизонт
Ясно
Почти ясно
Облачно
Пасмурно
Туман
Морось
Дождь
Снег
Ливень
Гроза
Уголь
Лагуна
Ле-Ман
Север
Ар-деко
Майами
Мокко
Будапешт
Ван Гог
Матча
Криптовалюта
Все
Поиск
Как в приложении
Ничего не найдено
Открывать по касанию
Часы
Курс
Выбрать
Настройки виджета
На главном экране
У каждого виджета могут быть своя монета, свой график и свой город
Моё местоположение
Город
Название города
Нет подключения к интернету
Анимация погоды
''')
add('uk', 'Українська', '''
Матовий годинник
Годинник, погода там, де ви зараз, і курс криптовалюти
Тема
Віджети
Додати
Мова
Як у телефоні
Прозорість фону віджета
Показати погоду там, де я
Оновлювати місце у фоні
Погода
Біткоїн
Завантажую
Потрібна геопозиція
Натисніть
Поруч із вами
Місце у фоні
Щоб віджет сам змінював місто, коли ви їдете, виберіть у налаштуваннях «%s». Місце округлюється приблизно до кілометра й потрібне лише для погоди (Open-Meteo) і назви міста.
Відкрити
Не зараз
Утримуйте порожнє місце на екрані, потім натисніть «Віджети»
Темний або світлий вигляд
Циферблат
Сторінки
Прилади
Горизонт
Ясно
Майже ясно
Хмарно
Похмуро
Туман
Мряка
Дощ
Сніг
Злива
Гроза
Вугілля
Лагуна
Ле-Ман
Північ
Ар-деко
Маямі
Мокко
Будапешт
Ван Гог
Матча
Криптовалюта
Усі
Пошук
Як у застосунку
Нічого не знайдено
Відкривати за дотиком
Годинник
Курс
Вибрати
Налаштування віджета
На головному екрані
Кожен віджет може мати власну монету, власний графік і власне місто
Моє місцезнаходження
Місто
Назва міста
Немає підключення до інтернету
Анімація погоди
''')
add('be', 'Беларуская', '''
Матавы гадзіннік
Гадзіннік, надвор’е там, дзе вы цяпер, і курс крыптавалюты
Тэма
Віджэты
Дадаць
Мова
Як у тэлефоне
Празрыстасць фону віджэта
Паказаць надвор’е там, дзе я
Абнаўляць месца ў фоне
Надвор’е
Біткойн
Загружаю
Патрэбна геапазіцыя
Націсніце
Побач з вамі
Месца ў фоне
Каб віджэт сам мяняў горад, калі вы едзеце, выберыце ў наладах «%s». Месца акругляецца прыкладна да кіламетра і патрэбна толькі для надвор’я (Open-Meteo) і назвы горада.
Адкрыць
Не цяпер
Утрымлівайце пустое месца на экране, потым націсніце «Віджэты»
Цёмны або светлы выгляд
Цыферблат
Старонкі
Прыборы
Гарызонт
Ясна
Амаль ясна
Воблачна
Пахмурна
Туман
Імжа
Дождж
Снег
Лівень
Навальніца
Вугаль
Лагуна
Ле-Ман
Поўнач
Ар-дэко
Маямі
Мока
Будапешт
Ван Гог
Матча
Крыптавалюта
Усе
Пошук
Як у праграме
Нічога не знойдзена
Адкрываць па дотыку
Гадзіннік
Курс
Выбраць
Налады віджэта
На галоўным экране
Кожны віджэт можа мець сваю манету, свой графік і свой горад
Маё месцазнаходжанне
Горад
Назва горада
Няма падключэння да інтэрнэту
Анімацыя надвор’я
''')
add('kk', 'Қазақша', '''
Жұмсақ сағат
Сағат, тұрған жеріңіздегі ауа райы және криптовалюта бағамы
Тақырып
Виджеттер
Қосу
Тіл
Телефондағыдай
Виджет фонының мөлдірлігі
Мен тұрған жердегі ауа райын көрсету
Орынды фонда жаңарту
Ауа райы
Биткоин
Жүктелуде
Орын дерегі қажет
Түртіңіз
Жаныңызда
Фондағы орын дерегі
Жолда жүргенде виджет қаланы өзі ауыстыруы үшін параметрлерден «%s» таңдаңыз. Орын шамамен бір километрге дейін дөңгелектенеді және тек ауа райы (Open-Meteo) мен қала атауы үшін қажет.
Ашу
Қазір емес
Экрандағы бос орынды басып тұрыңыз, содан кейін «Виджеттер» түймесін түртіңіз
Күңгірт не ашық көрініс
Циферблат
Беттер
Аспаптар
Көкжиек
Ашық
Негізінен ашық
Бұлтты
Бұлыңғыр
Тұман
Сіркіреме
Жаңбыр
Қар
Нөсер
Найзағай
Көмір
Лагуна
Ле-Ман
Солтүстік
Ар-деко
Майами
Мокко
Будапешт
Ван Гог
Матча
Криптовалюта
Барлығы
Іздеу
Қолданбадағыдай
Ештеңе табылмады
Түрткенде ашу
Сағат
Баға
Таңдау
Виджет параметрлері
Негізгі экранда
Әр виджеттің өз монетасы, өз графигі мен өз қаласы бола алады
Менің орналасқан жерім
Қала
Қала атауы
Интернет байланысы жоқ
Ауа райы анимациясы
''')
add('pl', 'Polski', '''
Matowy zegar
Zegar, pogoda tam, gdzie jesteś, i kurs kryptowaluty
Motyw
Widżety
Dodaj
Język
Jak w telefonie
Przezroczystość tła widżetu
Pokaż pogodę tam, gdzie jestem
Aktualizuj lokalizację w tle
Pogoda
Bitcoin
Wczytuję
Potrzebna lokalizacja
Dotknij
W pobliżu
Lokalizacja w tle
Aby widżet sam zmieniał miasto w podróży, wybierz w ustawieniach „%s”. Lokalizacja jest zaokrąglana do około kilometra i służy tylko do pogody (Open-Meteo) i nazwy miasta.
Otwórz
Nie teraz
Przytrzymaj puste miejsce na ekranie głównym, a potem dotknij „Widżety”
Ciemny lub jasny wygląd
Tarcza
Kartki
Wskaźniki
Horyzont
Bezchmurnie
Prawie bezchmurnie
Częściowe chmury
Pochmurno
Mgła
Mżawka
Deszcz
Śnieg
Ulewa
Burza
Węgiel
Laguna
Le Mans
Północ
Art déco
Miami
Mokka
Budapeszt
Van Gogh
Matcha
Kryptowaluta
Wszystkie
Szukaj
Jak w aplikacji
Nic nie znaleziono
Otwieraj po dotknięciu
Zegar
Cena
Wybierz
Ustawienia widżetu
Na ekranie głównym
Każdy widżet może mieć własną monetę, własny wykres i własne miasto
Moja lokalizacja
Miasto
Nazwa miasta
Brak połączenia z internetem
Animacja pogody
''')
add('cs', 'Čeština', '''
Matné hodiny
Hodiny, počasí tam, kde jste, a cena kryptoměny
Motiv
Widgety
Přidat
Jazyk
Jako v telefonu
Průhlednost pozadí widgetu
Zobrazit počasí tam, kde jsem
Aktualizovat polohu na pozadí
Počasí
Bitcoin
Načítám
Je potřeba poloha
Klepněte
Ve vašem okolí
Poloha na pozadí
Aby widget na cestách sám měnil město, vyberte v nastavení „%s“. Poloha se zaokrouhluje asi na kilometr a slouží jen pro počasí (Open-Meteo) a název města.
Otevřít
Teď ne
Podržte prázdné místo na ploše a potom klepněte na „Widgety“
Tmavý nebo světlý vzhled
Ciferník
Stránky
Přístroje
Horizont
Jasno
Skoro jasno
Polojasno
Zataženo
Mlha
Mrholení
Déšť
Sníh
Přeháňky
Bouřka
Uhlí
Laguna
Le Mans
Sever
Art deco
Miami
Moka
Budapešť
Van Gogh
Matcha
Kryptoměna
Všechny
Hledat
Stejně jako v aplikaci
Nic nenalezeno
Otevřít klepnutím
Hodiny
Cena
Vybrat
Nastavení widgetu
Na ploše
Každý widget může mít vlastní minci, vlastní graf a vlastní město
Moje poloha
Město
Název města
Bez připojení k internetu
Animace počasí
''')
add('sk', 'Slovenčina', '''
Matné hodiny
Hodiny, počasie tam, kde ste, a cena kryptomeny
Motív
Miniaplikácie
Pridať
Jazyk
Ako v telefóne
Priehľadnosť pozadia miniaplikácie
Zobraziť počasie tam, kde som
Aktualizovať polohu na pozadí
Počasie
Bitcoin
Načítavam
Je potrebná poloha
Klepnite
Vo vašom okolí
Poloha na pozadí
Aby miniaplikácia na cestách sama menila mesto, vyberte v nastaveniach „%s“. Poloha sa zaokrúhľuje asi na kilometer a slúži iba na počasie (Open-Meteo) a názov mesta.
Otvoriť
Teraz nie
Podržte prázdne miesto na ploche a potom klepnite na „Miniaplikácie“
Tmavý alebo svetlý vzhľad
Ciferník
Stránky
Prístroje
Horizont
Jasno
Takmer jasno
Polooblačno
Zamračené
Hmla
Mrholenie
Dážď
Sneh
Prehánky
Búrka
Uhlie
Lagúna
Le Mans
Sever
Art deco
Miami
Moka
Budapešť
Van Gogh
Matcha
Kryptomena
Všetky
Hľadať
Rovnako ako v aplikácii
Nič sa nenašlo
Otvoriť klepnutím
Hodiny
Cena
Vybrať
Nastavenia miniaplikácie
Na ploche
Každá miniaplikácia môže mať vlastnú mincu, vlastný graf a vlastné mesto
Moja poloha
Mesto
Názov mesta
Bez pripojenia na internet
Animácia počasia
''')
add('bg', 'Български', '''
Матов часовник
Часовник, времето там, където сте, и цената на криптовалута
Тема
Приспособления
Добавяне
Език
Като в телефона
Прозрачност на фона на приспособлението
Показване на времето там, където съм
Обновяване на местоположението на заден план
Времето
Биткойн
Зареждане
Нужно е местоположение
Докоснете
Близо до вас
Местоположение на заден план
За да сменя приспособлението града, докато пътувате, изберете „%s“ в настройките. Местоположението се закръглява до около километър и се използва само за времето (Open-Meteo) и името на града.
Отваряне
Не сега
Задръжте празно място на началния екран и докоснете „Приспособления“
Тъмен или светъл вид
Циферблат
Страници
Уреди
Хоризонт
Ясно
Предимно ясно
Разкъсани облаци
Облачно
Мъгла
Ръмеж
Дъжд
Сняг
Превалявания
Гръмотевици
Въглен
Лагуна
Льо Ман
Север
Ар деко
Маями
Мока
Будапеща
Ван Гог
Матча
Криптовалута
Всички
Търсене
Както в приложението
Няма резултати
Отваряне при докосване
Часовник
Цена
Избор
Настройки на приспособлението
На началния екран
Всяко приспособление може да има своя монета, своя графика и свой град
Моето местоположение
Град
Име на град
Няма връзка с интернет
Анимация на времето
''')
add('sr', 'Српски', '''
Мат сат
Сат, време тамо где сте и цена криптовалуте
Тема
Виџети
Додај
Језик
Као на телефону
Провидност позадине виџета
Прикажи време тамо где сам
Ажурирај локацију у позадини
Време
Биткоин
Учитавам
Потребна је локација
Додирните
У вашој близини
Локација у позадини
Да би виџет сам мењао град док путујете, изаберите „%s“ у подешавањима. Локација се заокружује на око километар и користи се само за време (Open-Meteo) и назив града.
Отвори
Не сада
Задржите празно место на почетном екрану, па додирните „Виџети“
Тамни или светли изглед
Бројчаник
Странице
Инструменти
Хоризонт
Ведро
Претежно ведро
Мало облака
Облачно
Магла
Ситна киша
Киша
Снег
Пљускови
Грмљавина
Угаљ
Лагуна
Ле Ман
Север
Ар деко
Мајами
Мока
Будимпешта
Ван Гог
Матча
Криптовалута
Све
Претрага
Као у апликацији
Ништа није пронађено
Отварање на додир
Сат
Цена
Изабери
Подешавања виџета
На почетном екрану
Сваки виџет може имати своју валуту, свој графикон и свој град
Моја локација
Град
Назив града
Нема интернет везе
Анимација времена
''')
add('hr', 'Hrvatski', '''
Mat sat
Sat, vrijeme ondje gdje ste i cijena kriptovalute
Tema
Widgeti
Dodaj
Jezik
Kao na telefonu
Prozirnost pozadine widgeta
Prikaži vrijeme ondje gdje sam
Ažuriraj lokaciju u pozadini
Vrijeme
Bitcoin
Učitavam
Potrebna je lokacija
Dodirnite
U vašoj blizini
Lokacija u pozadini
Da bi widget sam mijenjao grad dok putujete, odaberite „%s” u postavkama. Lokacija se zaokružuje na oko kilometar i koristi se samo za vrijeme (Open-Meteo) i naziv grada.
Otvori
Ne sada
Zadržite prazno mjesto na početnom zaslonu, a zatim dodirnite „Widgeti”
Tamni ili svijetli izgled
Brojčanik
Stranice
Instrumenti
Horizont
Vedro
Pretežno vedro
Malo oblaka
Oblačno
Magla
Rosulja
Kiša
Snijeg
Pljuskovi
Grmljavina
Ugljen
Laguna
Le Mans
Sjever
Art deco
Miami
Moka
Budimpešta
Van Gogh
Matcha
Kriptovaluta
Sve
Traži
Kao u aplikaciji
Nema rezultata
Otvaranje dodirom
Sat
Cijena
Odaberi
Postavke widgeta
Na početnom zaslonu
Svaki widget može imati svoju valutu, svoj grafikon i svoj grad
Moja lokacija
Grad
Naziv grada
Nema internetske veze
Animacija vremena
''')
add('ro', 'Română', '''
Ceas mat
Ceas, vremea acolo unde ești și prețul unei criptomonede
Temă
Widgeturi
Adaugă
Limbă
Ca pe telefon
Transparența fundalului widgetului
Arată vremea acolo unde sunt
Actualizează locația în fundal
Vremea
Bitcoin
Se încarcă
E nevoie de locație
Atinge
Lângă tine
Locația în fundal
Pentru ca widgetul să schimbe orașul când călătorești, alege „%s” în setări. Locația este rotunjită la aproximativ un kilometru și se folosește doar pentru vreme (Open-Meteo) și numele orașului.
Deschide
Nu acum
Ține apăsat pe un loc gol din ecranul de pornire, apoi atinge „Widgeturi”
Aspect închis sau deschis
Cadran
Pagini
Instrumente
Orizont
Senin
Mai mult senin
Parțial noros
Înnorat
Ceață
Burniță
Ploaie
Ninsoare
Averse
Furtună
Cărbune
Lagună
Le Mans
Nord
Art deco
Miami
Moca
Budapesta
Van Gogh
Matcha
Criptomonedă
Toate
Caută
La fel ca în aplicație
Niciun rezultat
Deschide la atingere
Ceas
Preț
Alege
Setările widgetului
Pe ecranul de pornire
Fiecare widget poate avea propria monedă, propriul grafic și propriul oraș
Locația mea
Oraș
Numele orașului
Fără conexiune la internet
Animația vremii
''')
add('hu', 'Magyar', '''
Matt óra
Óra, helyi időjárás és egy kriptovaluta árfolyama
Téma
Modulok
Hozzáadás
Nyelv
Mint a telefonon
A modul hátterének átlátszósága
Időjárás mutatása ott, ahol vagyok
Hely frissítése a háttérben
Időjárás
Bitcoin
Betöltés
Helyadat szükséges
Koppints ide
A közeledben
Helyadat a háttérben
Ahhoz, hogy a modul utazás közben magától várost váltson, válaszd a beállításokban ezt: „%s”. A helyadatot körülbelül egy kilométerre kerekítjük, és csak az időjáráshoz (Open-Meteo) és a város nevéhez használjuk.
Megnyitás
Most nem
Tartsd nyomva a kezdőképernyő egy üres részét, majd koppints a „Modulok” elemre
Sötét vagy világos megjelenés
Számlap
Lapok
Műszerek
Horizont
Derült
Többnyire derült
Részben felhős
Borult
Köd
Szitálás
Eső
Havazás
Zápor
Zivatar
Szén
Lagúna
Le Mans
Észak
Art deco
Miami
Mokka
Budapest
Van Gogh
Matcha
Kriptovaluta
Összes
Keresés
Mint az alkalmazásban
Nincs találat
Megnyitás koppintásra
Óra
Ár
Kiválasztás
A modul beállításai
A kezdőképernyőn
Minden modulnak lehet saját érméje, saját grafikonja és saját városa
Saját tartózkodási helyem
Város
Város neve
Nincs internetkapcsolat
Időjárás-animáció
''')
add('de', 'Deutsch', '''
Matte Uhr
Uhr, Wetter an deinem Ort und der Kurs einer Kryptowährung
Farbschema
Widgets
Hinzufügen
Sprache
Wie auf dem Telefon
Transparenz des Widget-Hintergrunds
Wetter an meinem Ort zeigen
Standort im Hintergrund aktualisieren
Wetter
Bitcoin
Wird geladen
Standort nötig
Antippen
In deiner Nähe
Standort im Hintergrund
Damit das Widget unterwegs selbst die Stadt wechselt, wähle in den Einstellungen „%s“. Der Standort wird auf etwa einen Kilometer gerundet und nur für das Wetter (Open-Meteo) und den Namen der Stadt verwendet.
Öffnen
Nicht jetzt
Halte eine freie Stelle auf dem Startbildschirm gedrückt und tippe dann auf „Widgets“
Dunkel oder hell
Zifferblatt
Klappuhr
Instrumente
Horizont
Klar
Überwiegend klar
Teils bewölkt
Bedeckt
Nebel
Nieselregen
Regen
Schnee
Schauer
Gewitter
Kohle
Lagune
Le Mans
Nord
Art déco
Miami
Mokka
Budapest
Van Gogh
Matcha
Kryptowährung
Alle
Suchen
Wie in der App
Nichts gefunden
Beim Antippen öffnen
Uhr
Kurs
Auswählen
Widget-Einstellungen
Auf dem Startbildschirm
Jedes Widget kann seine eigene Währung, seinen eigenen Chart und seine eigene Stadt haben
Mein Standort
Stadt
Name der Stadt
Keine Internetverbindung
Wetteranimation
''')
add('nl', 'Nederlands', '''
Matte klok
Klok, het weer waar je bent en de koers van een cryptomunt
Thema
Widgets
Toevoegen
Taal
Zoals op de telefoon
Transparantie van de widgetachtergrond
Weer tonen waar ik ben
Locatie op de achtergrond bijwerken
Weer
Bitcoin
Laden
Locatie nodig
Tik hier
Bij jou in de buurt
Locatie op de achtergrond
Kies ‘%s’ in de instellingen als je wilt dat de widget onderweg zelf van stad wisselt. De locatie wordt afgerond op ongeveer een kilometer en alleen gebruikt voor het weer (Open-Meteo) en de naam van de stad.
Openen
Niet nu
Houd een lege plek op het startscherm ingedrukt en tik op ‘Widgets’
Donker of licht
Wijzerplaat
Klapklok
Meters
Horizon
Helder
Vrij helder
Half bewolkt
Bewolkt
Mist
Motregen
Regen
Sneeuw
Buien
Onweer
Houtskool
Lagune
Le Mans
Noord
Art deco
Miami
Mokka
Boedapest
Van Gogh
Matcha
Cryptomunt
Alle
Zoeken
Zoals in de app
Niets gevonden
Openen bij tikken
Klok
Prijs
Kiezen
Widgetinstellingen
Op het startscherm
Elke widget kan een eigen munt, een eigen grafiek en een eigen stad hebben
Mijn locatie
Stad
Naam van de stad
Geen internetverbinding
Weeranimatie
''')
add('fr', 'Français', '''
Horloge mate
Horloge, météo là où vous êtes et cours d’une cryptomonnaie
Thème
Widgets
Ajouter
Langue
Comme le téléphone
Transparence du fond du widget
Afficher la météo là où je suis
Actualiser la position en arrière-plan
Météo
Bitcoin
Chargement
Position requise
Touchez ici
Près de vous
Position en arrière-plan
Pour que le widget change de ville quand vous voyagez, choisissez « %s » dans les paramètres. La position est arrondie à environ un kilomètre et ne sert qu’à la météo (Open-Meteo) et au nom de la ville.
Ouvrir
Pas maintenant
Appuyez longuement sur un espace vide de l’écran d’accueil, puis touchez « Widgets »
Sombre ou clair
Cadran
Volets
Instruments
Horizon
Dégagé
Plutôt dégagé
Nuageux
Couvert
Brouillard
Bruine
Pluie
Neige
Averses
Orage
Charbon
Lagon
Le Mans
Nord
Art déco
Miami
Moka
Budapest
Van Gogh
Matcha
Cryptomonnaie
Toutes
Rechercher
Comme dans l’appli
Aucun résultat
Ouvrir au toucher
Horloge
Prix
Choisir
Paramètres du widget
Sur l’écran d’accueil
Chaque widget peut avoir sa propre monnaie, son propre graphique et sa propre ville
Ma position
Ville
Nom de la ville
Pas de connexion Internet
Animation météo
''')
add('it', 'Italiano', '''
Orologio opaco
Orologio, meteo dove ti trovi e prezzo di una criptovaluta
Tema
Widget
Aggiungi
Lingua
Come nel telefono
Trasparenza dello sfondo del widget
Mostra il meteo dove sono
Aggiorna la posizione in background
Meteo
Bitcoin
Caricamento
Serve la posizione
Tocca qui
Vicino a te
Posizione in background
Perché il widget cambi città mentre viaggi, scegli «%s» nelle impostazioni. La posizione è arrotondata a circa un chilometro e serve solo per il meteo (Open-Meteo) e il nome della città.
Apri
Non ora
Tieni premuto uno spazio vuoto della schermata Home, poi tocca «Widget»
Scuro o chiaro
Quadrante
Pagine
Strumenti
Orizzonte
Sereno
Quasi sereno
Poco nuvoloso
Coperto
Nebbia
Pioviggine
Pioggia
Neve
Rovesci
Temporale
Carbone
Laguna
Le Mans
Nord
Art déco
Miami
Moka
Budapest
Van Gogh
Matcha
Criptovaluta
Tutte
Cerca
Come nell’app
Nessun risultato
Apri al tocco
Orologio
Prezzo
Scegli
Impostazioni del widget
Nella schermata Home
Ogni widget può avere la propria valuta, il proprio grafico e la propria città
La mia posizione
Città
Nome della città
Nessuna connessione a Internet
Animazione del meteo
''')
add('pt', 'Português', '''
Relógio fosco
Relógio, o clima onde você está e o preço de uma criptomoeda
Tema
Widgets
Adicionar
Idioma
Igual ao telefone
Transparência do fundo do widget
Mostrar o clima onde estou
Atualizar o local em segundo plano
Clima
Bitcoin
Carregando
Falta a localização
Toque aqui
Perto de você
Localização em segundo plano
Para o widget mudar de cidade quando você viaja, escolha “%s” nas configurações. A localização é arredondada para cerca de um quilômetro e usada só para o clima (Open-Meteo) e o nome da cidade.
Abrir
Agora não
Toque e segure um espaço vazio da tela inicial e depois toque em “Widgets”
Escuro ou claro
Mostrador
Páginas
Instrumentos
Horizonte
Céu limpo
Quase limpo
Algumas nuvens
Nublado
Neblina
Garoa
Chuva
Neve
Pancadas
Trovoada
Carvão
Lagoa
Le Mans
Norte
Art déco
Miami
Moca
Budapeste
Van Gogh
Matcha
Criptomoeda
Todas
Buscar
Como no app
Nada encontrado
Abrir ao tocar
Relógio
Preço
Escolher
Configurações do widget
Na tela inicial
Cada widget pode ter sua própria moeda, seu próprio gráfico e sua própria cidade
Minha localização
Cidade
Nome da cidade
Sem conexão com a internet
Animação do clima
''')
add('sv', 'Svenska', '''
Matt klocka
Klocka, vädret där du är och kursen på en kryptovaluta
Tema
Widgetar
Lägg till
Språk
Som i telefonen
Genomskinlighet för widgetens bakgrund
Visa vädret där jag är
Uppdatera platsen i bakgrunden
Väder
Bitcoin
Läser in
Plats behövs
Tryck här
Nära dig
Plats i bakgrunden
Välj ”%s” i inställningarna så byter widgeten stad när du reser. Platsen avrundas till ungefär en kilometer och används bara för vädret (Open-Meteo) och stadens namn.
Öppna
Inte nu
Håll fingret på en tom yta på startskärmen och tryck på ”Widgetar”
Mörkt eller ljust
Urtavla
Blad
Instrument
Horisont
Klart
Mestadels klart
Halvklart
Mulet
Dimma
Duggregn
Regn
Snö
Skurar
Åska
Kol
Lagun
Le Mans
Nord
Art déco
Miami
Mocka
Budapest
Van Gogh
Matcha
Kryptovaluta
Alla
Sök
Som i appen
Inget hittades
Öppna vid tryck
Klocka
Pris
Välj
Widgetinställningar
På startskärmen
Varje widget kan ha sin egen valuta, sitt eget diagram och sin egen stad
Min plats
Stad
Stadens namn
Ingen internetanslutning
Väderanimation
''')
add('nb', 'Norsk', '''
Matt klokke
Klokke, været der du er og kursen på en kryptovaluta
Tema
Moduler
Legg til
Språk
Som på telefonen
Gjennomsiktighet for modulens bakgrunn
Vis været der jeg er
Oppdater posisjonen i bakgrunnen
Vær
Bitcoin
Laster inn
Trenger posisjon
Trykk her
Nær deg
Posisjon i bakgrunnen
Velg «%s» i innstillingene, så bytter modulen by når du reiser. Posisjonen rundes av til omtrent en kilometer og brukes bare til været (Open-Meteo) og navnet på byen.
Åpne
Ikke nå
Hold fingeren på et tomt sted på startskjermen, og trykk på «Moduler»
Mørkt eller lyst
Urskive
Blad
Instrumenter
Horisont
Klart
Stort sett klart
Delvis skyet
Overskyet
Tåke
Yr
Regn
Snø
Regnbyger
Torden
Kull
Lagune
Le Mans
Nord
Art deco
Miami
Mokka
Budapest
Van Gogh
Matcha
Kryptovaluta
Alle
Søk
Som i appen
Ingen treff
Åpne ved trykk
Klokke
Pris
Velg
Modulinnstillinger
På startskjermen
Hver modul kan ha sin egen valuta, sin egen graf og sin egen by
Min posisjon
By
Navn på byen
Ingen internettforbindelse
Væranimasjon
''')
add('da', 'Dansk', '''
Mat ur
Ur, vejret hvor du er, og kursen på en kryptovaluta
Tema
Widgets
Tilføj
Sprog
Som på telefonen
Gennemsigtighed for widgettens baggrund
Vis vejret, hvor jeg er
Opdater placeringen i baggrunden
Vejr
Bitcoin
Indlæser
Placering mangler
Tryk her
Nær dig
Placering i baggrunden
Vælg “%s” i indstillingerne, så skifter widgetten by, når du rejser. Placeringen afrundes til cirka en kilometer og bruges kun til vejret (Open-Meteo) og byens navn.
Åbn
Ikke nu
Hold fingeren på et tomt sted på startskærmen, og tryk på “Widgets”
Mørkt eller lyst
Urskive
Blade
Instrumenter
Horisont
Klart
Overvejende klart
Delvist skyet
Overskyet
Tåge
Støvregn
Regn
Sne
Byger
Torden
Kul
Lagune
Le Mans
Nord
Art deco
Miami
Mokka
Budapest
Van Gogh
Matcha
Kryptovaluta
Alle
Søg
Som i appen
Intet fundet
Åbn ved tryk
Ur
Pris
Vælg
Widgetindstillinger
På startskærmen
Hver widget kan have sin egen valuta, sin egen graf og sin egen by
Min placering
By
Byens navn
Ingen internetforbindelse
Vejranimation
''')
add('fi', 'Suomi', '''
Mattakello
Kello, sää siellä missä olet ja kryptovaluutan hinta
Teema
Widgetit
Lisää
Kieli
Sama kuin puhelimessa
Widgetin taustan läpinäkyvyys
Näytä sää siellä missä olen
Päivitä sijainti taustalla
Sää
Bitcoin
Ladataan
Sijainti tarvitaan
Napauta
Lähelläsi
Sijainti taustalla
Valitse asetuksissa ”%s”, niin widget vaihtaa kaupunkia matkustaessasi. Sijainti pyöristetään noin kilometriin, ja sitä käytetään vain säähän (Open-Meteo) ja kaupungin nimeen.
Avaa
Ei nyt
Paina pitkään aloitusnäytön tyhjää kohtaa ja napauta ”Widgetit”
Tumma tai vaalea
Kellotaulu
Lehdet
Mittarit
Horisontti
Selkeää
Melko selkeää
Puolipilvistä
Pilvistä
Sumua
Tihkua
Sadetta
Lumisadetta
Sadekuuroja
Ukkosta
Hiili
Laguuni
Le Mans
Pohjola
Art deco
Miami
Mokka
Budapest
Van Gogh
Matcha
Kryptovaluutta
Kaikki
Haku
Kuten sovelluksessa
Ei tuloksia
Avaa napauttamalla
Kello
Hinta
Valitse
Widgetin asetukset
Aloitusnäytöllä
Jokaisella widgetillä voi olla oma valuutta, oma kaavio ja oma kaupunki
Oma sijainti
Kaupunki
Kaupungin nimi
Ei internetyhteyttä
Sääanimaatio
''')
add('el', 'Ελληνικά', '''
Ματ ρολόι
Ρολόι, ο καιρός εκεί που είστε και η τιμή ενός κρυπτονομίσματος
Θέμα
Γραφικά στοιχεία
Προσθήκη
Γλώσσα
Όπως στο τηλέφωνο
Διαφάνεια φόντου γραφικού στοιχείου
Εμφάνιση καιρού εκεί που είμαι
Ενημέρωση τοποθεσίας στο παρασκήνιο
Καιρός
Bitcoin
Φόρτωση
Απαιτείται τοποθεσία
Πατήστε εδώ
Κοντά σας
Τοποθεσία στο παρασκήνιο
Για να αλλάζει το γραφικό στοιχείο πόλη όταν ταξιδεύετε, επιλέξτε «%s» στις ρυθμίσεις. Η τοποθεσία στρογγυλοποιείται περίπου στο ένα χιλιόμετρο και χρησιμοποιείται μόνο για τον καιρό (Open-Meteo) και το όνομα της πόλης.
Άνοιγμα
Όχι τώρα
Πατήστε παρατεταμένα σε ένα κενό σημείο της αρχικής οθόνης και μετά πατήστε «Γραφικά στοιχεία»
Σκούρο ή ανοιχτό
Καντράν
Σελίδες
Όργανα
Ορίζοντας
Αίθριος
Σχεδόν αίθριος
Λίγα σύννεφα
Συννεφιά
Ομίχλη
Ψιχάλα
Βροχή
Χιόνι
Μπόρες
Καταιγίδα
Κάρβουνο
Λαγκούνα
Λε Μαν
Βορράς
Αρ ντεκό
Μαϊάμι
Μόκα
Βουδαπέστη
Βαν Γκογκ
Μάτσα
Κρυπτονόμισμα
Όλα
Αναζήτηση
Όπως στην εφαρμογή
Δεν βρέθηκε τίποτα
Άνοιγμα με πάτημα
Ρολόι
Τιμή
Επιλογή
Ρυθμίσεις γραφικού στοιχείου
Στην αρχική οθόνη
Κάθε γραφικό στοιχείο μπορεί να έχει δικό του νόμισμα, δικό του γράφημα και δική του πόλη
Η τοποθεσία μου
Πόλη
Όνομα πόλης
Δεν υπάρχει σύνδεση στο διαδίκτυο
Κίνηση του καιρού
''')
add('tr', 'Türkçe', '''
Mat saat
Saat, bulunduğunuz yerde hava durumu ve bir kripto paranın fiyatı
Tema
Widget’lar
Ekle
Dil
Telefondaki gibi
Widget arka planının saydamlığı
Bulunduğum yerin havasını göster
Konumu arka planda güncelle
Hava durumu
Bitcoin
Yükleniyor
Konum gerekli
Dokunun
Yakınınızda
Arka planda konum
Seyahat ederken widget’ın şehri kendisinin değiştirmesi için ayarlarda “%s” seçeneğini belirleyin. Konum yaklaşık bir kilometreye yuvarlanır ve yalnızca hava durumu (Open-Meteo) ile şehrin adı için kullanılır.
Aç
Şimdi değil
Ana ekranda boş bir yere basılı tutun, ardından “Widget’lar”a dokunun
Koyu veya açık
Kadran
Sayfalar
Göstergeler
Ufuk
Açık
Çoğunlukla açık
Parçalı bulutlu
Kapalı
Sis
Çiseleme
Yağmur
Kar
Sağanak
Gök gürültülü
Kömür
Lagün
Le Mans
Kuzey
Art deco
Miami
Moka
Budapeşte
Van Gogh
Matcha
Kripto para
Tümü
Ara
Uygulamadaki gibi
Sonuç yok
Dokununca aç
Saat
Fiyat
Seç
Widget ayarları
Ana ekranda
Her widget’ın kendi kripto parası, kendi grafiği ve kendi şehri olabilir
Konumum
Şehir
Şehir adı
İnternet bağlantısı yok
Hava durumu animasyonu
''')
add('he', 'עברית', '''
שעון מט
שעון, מזג האוויר במקום שבו אתם נמצאים ומחיר של מטבע קריפטו
ערכת צבעים
ווידג׳טים
הוספה
שפה
כמו בטלפון
שקיפות הרקע של הווידג׳ט
הצגת מזג האוויר במקום שבו אני
עדכון המיקום ברקע
מזג האוויר
ביטקוין
בטעינה
נדרש מיקום
הקישו כאן
בקרבתכם
מיקום ברקע
כדי שהווידג׳ט יחליף עיר כשאתם בדרך, בחרו בהגדרות באפשרות „%s”. המיקום מעוגל לכקילומטר אחד ומשמש רק למזג האוויר (Open-Meteo) ולשם העיר.
פתיחה
לא עכשיו
לחצו לחיצה ארוכה על מקום ריק במסך הבית ואז הקישו על „ווידג׳טים”
כהה או בהיר
לוח שעון
דפים
מחוונים
אופק
בהיר
בהיר ברובו
מעונן חלקית
מעונן
ערפל
טפטוף
גשם
שלג
ממטרים
סופת רעמים
פחם
לגונה
לה מאן
צפון
ארט דקו
מיאמי
מוקה
בודפשט
ואן גוך
מאצ׳ה
מטבע קריפטו
הכול
חיפוש
כמו באפליקציה
לא נמצא דבר
פתיחה בהקשה
שעון
מחיר
בחירה
הגדרות הווידג׳ט
במסך הבית
לכל ווידג׳ט יכולים להיות מטבע, גרף ועיר משלו
המיקום שלי
עיר
שם העיר
אין חיבור לאינטרנט
הנפשת מזג האוויר
''')
add('ar', 'العربية', '''
ساعة ناعمة
ساعة والطقس حيث أنت وسعر عملة مشفّرة
المظهر
التطبيقات المصغّرة
إضافة
اللغة
مثل الهاتف
شفافية خلفية التطبيق المصغّر
عرض الطقس حيث أنا
تحديث الموقع في الخلفية
الطقس
بيتكوين
جارٍ التحميل
الموقع مطلوب
اضغط هنا
بالقرب منك
الموقع في الخلفية
ليغيّر التطبيق المصغّر المدينة أثناء تنقلك، اختر «%s» في الإعدادات. يُقرَّب الموقع إلى نحو كيلومتر واحد ويُستخدم فقط للطقس (Open-Meteo) واسم المدينة.
فتح
ليس الآن
اضغط مطوّلاً على مكان فارغ في الشاشة الرئيسية ثم اختر «التطبيقات المصغّرة»
داكن أو فاتح
قرص الساعة
صفحات
عدّادات
الأفق
صافٍ
صافٍ غالبًا
غائم جزئيًا
غائم
ضباب
رذاذ
مطر
ثلج
زخّات مطر
عاصفة رعدية
فحم
بحيرة
لومان
الشمال
آرت ديكو
ميامي
موكا
بودابست
فان غوخ
ماتشا
عملة مشفّرة
الكل
بحث
كما في التطبيق
لا توجد نتائج
الفتح عند النقر
الساعة
السعر
اختيار
إعدادات التطبيق المصغّر
على الشاشة الرئيسية
يمكن أن تكون لكل تطبيق مصغّر عملة ورسم بياني ومدينة خاصة به
موقعي
المدينة
اسم المدينة
لا يوجد اتصال بالإنترنت
حركة الطقس
''')
add('hi', 'हिन्दी', '''
मैट घड़ी
घड़ी, जहाँ आप हैं वहाँ का मौसम और क्रिप्टोकरेंसी का भाव
थीम
विजेट
जोड़ें
भाषा
फ़ोन जैसी
विजेट की पृष्ठभूमि की पारदर्शिता
मैं जहाँ हूँ वहाँ का मौसम दिखाएँ
बैकग्राउंड में जगह अपडेट करें
मौसम
बिटकॉइन
लोड हो रहा है
जगह की जानकारी चाहिए
टैप करें
आपके पास
बैकग्राउंड में जगह
यात्रा के दौरान विजेट अपने-आप शहर बदले, इसके लिए सेटिंग में “%s” चुनें। जगह को लगभग एक किलोमीटर तक पूर्णांकित किया जाता है और इसका इस्तेमाल सिर्फ़ मौसम (Open-Meteo) और शहर के नाम के लिए होता है।
खोलें
अभी नहीं
होम स्क्रीन पर खाली जगह को दबाकर रखें, फिर “विजेट” पर टैप करें
गहरा या हल्का
डायल
पन्ने
मीटर
क्षितिज
साफ़
ज़्यादातर साफ़
आंशिक बादल
घने बादल
कोहरा
बूँदाबाँदी
बारिश
बर्फ़
बौछारें
आँधी-तूफ़ान
चारकोल
लैगून
ले मां
नॉर्ड
आर्ट डेको
मयामी
मोका
बुडापेस्ट
वैन गॉग
माचा
क्रिप्टोकरेंसी
सभी
खोजें
ऐप जैसा
कुछ नहीं मिला
टैप करने पर खोलें
घड़ी
कीमत
चुनें
विजेट की सेटिंग
होम स्क्रीन पर
हर विजेट का अपना कॉइन, अपना चार्ट और अपना शहर हो सकता है
मेरी जगह
शहर
शहर का नाम
इंटरनेट कनेक्शन नहीं है
मौसम का ऐनिमेशन
''')
add('id', 'Indonesia', '''
Jam Matte
Jam, cuaca di tempat Anda, dan harga mata uang kripto
Tema
Widget
Tambahkan
Bahasa
Sama seperti ponsel
Transparansi latar widget
Tampilkan cuaca di tempat saya
Perbarui lokasi di latar belakang
Cuaca
Bitcoin
Memuat
Perlu lokasi
Ketuk di sini
Di dekat Anda
Lokasi di latar belakang
Agar widget mengganti kota saat Anda bepergian, pilih “%s” di setelan. Lokasi dibulatkan ke sekitar satu kilometer dan hanya dipakai untuk cuaca (Open-Meteo) dan nama kota.
Buka
Nanti saja
Sentuh lama tempat kosong di layar utama, lalu ketuk “Widget”
Gelap atau terang
Muka Jam
Halaman
Instrumen
Cakrawala
Cerah
Umumnya cerah
Sebagian berawan
Mendung
Kabut
Gerimis
Hujan
Salju
Hujan deras
Badai petir
Arang
Laguna
Le Mans
Nord
Art Deco
Miami
Moka
Budapest
Van Gogh
Matcha
Mata uang kripto
Semua
Cari
Sama seperti di aplikasi
Tidak ada hasil
Buka saat diketuk
Jam
Harga
Pilih
Setelan widget
Di layar utama
Setiap widget bisa punya koin, grafik, dan kotanya sendiri
Lokasi saya
Kota
Nama kota
Tidak ada koneksi internet
Animasi cuaca
''')
add('vi', 'Tiếng Việt', '''
Đồng hồ Matte
Đồng hồ, thời tiết nơi bạn đang ở và giá tiền mã hóa
Chủ đề
Tiện ích
Thêm
Ngôn ngữ
Giống điện thoại
Độ trong suốt của nền tiện ích
Hiện thời tiết nơi tôi ở
Cập nhật vị trí trong nền
Thời tiết
Bitcoin
Đang tải
Cần vị trí
Nhấn vào đây
Gần bạn
Vị trí trong nền
Để tiện ích tự đổi thành phố khi bạn di chuyển, hãy chọn “%s” trong phần cài đặt. Vị trí được làm tròn khoảng một kilômét và chỉ dùng cho thời tiết (Open-Meteo) và tên thành phố.
Mở
Để sau
Chạm và giữ chỗ trống trên màn hình chính, rồi nhấn “Tiện ích”
Tối hoặc sáng
Mặt số
Lật trang
Đồng hồ đo
Chân trời
Quang đãng
Ít mây
Có mây
Nhiều mây
Sương mù
Mưa phùn
Mưa
Tuyết
Mưa rào
Dông
Than
Đầm phá
Le Mans
Nord
Art Deco
Miami
Mocha
Budapest
Van Gogh
Matcha
Tiền mã hóa
Tất cả
Tìm kiếm
Như trong ứng dụng
Không tìm thấy
Mở khi nhấn
Đồng hồ
Giá
Chọn
Cài đặt tiện ích
Trên màn hình chính
Mỗi tiện ích có thể có đồng tiền, biểu đồ và thành phố riêng
Vị trí của tôi
Thành phố
Tên thành phố
Không có kết nối internet
Hiệu ứng thời tiết
''')
add('th', 'ไทย', '''
นาฬิกาผิวด้าน
นาฬิกา สภาพอากาศในที่ที่คุณอยู่ และราคาคริปโต
ธีม
วิดเจ็ต
เพิ่ม
ภาษา
เหมือนโทรศัพท์
ความโปร่งใสของพื้นหลังวิดเจ็ต
แสดงอากาศตรงที่ฉันอยู่
อัปเดตตำแหน่งในเบื้องหลัง
อากาศ
บิตคอยน์
กำลังโหลด
ต้องใช้ตำแหน่ง
แตะที่นี่
ใกล้คุณ
ตำแหน่งในเบื้องหลัง
เพื่อให้วิดเจ็ตเปลี่ยนเมืองเองเมื่อคุณเดินทาง ให้เลือก “%s” ในการตั้งค่า ตำแหน่งจะถูกปัดเป็นราวหนึ่งกิโลเมตร และใช้เฉพาะกับสภาพอากาศ (Open-Meteo) และชื่อเมืองเท่านั้น
เปิด
ไว้ทีหลัง
แตะที่ว่างบนหน้าจอหลักค้างไว้ แล้วแตะ “วิดเจ็ต”
มืดหรือสว่าง
หน้าปัด
พลิกหน้า
มาตรวัด
เส้นขอบฟ้า
แจ่มใส
ค่อนข้างแจ่มใส
มีเมฆบางส่วน
มีเมฆมาก
หมอก
ฝนปรอย
ฝน
หิมะ
ฝนซู่
พายุฝนฟ้าคะนอง
ถ่าน
ลากูน
เลอม็อง
นอร์ด
อาร์ตเดโค
ไมอามี
มอคค่า
บูดาเปสต์
แวนโก๊ะ
มัทฉะ
คริปโต
ทั้งหมด
ค้นหา
เหมือนในแอป
ไม่พบผลลัพธ์
เปิดเมื่อแตะ
นาฬิกา
ราคา
เลือก
การตั้งค่าวิดเจ็ต
บนหน้าจอหลัก
วิดเจ็ตแต่ละอันมีเหรียญ กราฟ และเมืองของตัวเองได้
ตำแหน่งของฉัน
เมือง
ชื่อเมือง
ไม่มีการเชื่อมต่ออินเทอร์เน็ต
ภาพเคลื่อนไหวของอากาศ
''')
add('zh-CN', '简体中文', '''
哑光时钟
时钟、所在地天气和加密货币价格
主题
微件
添加
语言
跟随手机
微件背景透明度
显示我所在位置的天气
在后台更新位置
天气
比特币
正在加载
需要位置信息
点按此处
您附近
后台位置信息
想让微件在您出行时自动切换城市，请在设置中选择“%s”。位置会取整到约一公里，仅用于天气 (Open-Meteo) 和城市名称。
打开
暂不
长按主屏幕空白处，然后点按“微件”
深色或浅色
表盘
翻页
仪表
地平线
晴
大部晴朗
多云
阴
雾
毛毛雨
雨
雪
阵雨
雷暴
木炭
潟湖
勒芒
北方
装饰艺术
迈阿密
摩卡
布达佩斯
梵高
抹茶
加密货币
全部
搜索
与应用相同
未找到结果
点按时打开
时钟
价格
选择
微件设置
主屏幕上
每个微件都可以有自己的币种、图表和城市
我的位置
城市
城市名称
无网络连接
天气动画
''')
add('zh-TW', '繁體中文', '''
霧面時鐘
時鐘、所在地天氣與加密貨幣價格
主題
小工具
新增
語言
跟隨手機
小工具背景透明度
顯示我所在位置的天氣
在背景更新位置
天氣
比特幣
載入中
需要位置資訊
輕觸這裡
你附近
背景位置資訊
想讓小工具在你移動時自動切換城市，請在設定中選擇「%s」。位置會取整到約一公里，只用於天氣 (Open-Meteo) 和城市名稱。
開啟
暫時不要
長按主畫面空白處，然後輕觸「小工具」
深色或淺色
錶面
翻頁
儀表
地平線
晴
大致晴朗
多雲
陰
霧
毛毛雨
雨
雪
陣雨
雷雨
木炭
潟湖
利曼
北方
裝飾藝術
邁阿密
摩卡
布達佩斯
梵谷
抹茶
加密貨幣
全部
搜尋
與應用程式相同
找不到結果
輕觸時開啟
時鐘
價格
選擇
小工具設定
主畫面上
每個小工具都可以有自己的幣種、圖表和城市
我的位置
城市
城市名稱
沒有網路連線
天氣動畫
''')
add('ja', '日本語', '''
マット時計
時計、現在地の天気、暗号資産の価格
テーマ
ウィジェット
追加
言語
スマートフォンと同じ
ウィジェット背景の透明度
現在地の天気を表示
バックグラウンドで位置を更新
天気
ビットコイン
読み込み中
位置情報が必要です
タップ
現在地付近
バックグラウンドの位置情報
移動に合わせてウィジェットの都市を自動で切り替えるには、設定で「%s」を選んでください。位置は約1 kmに丸められ、天気（Open-Meteo）と都市名にのみ使われます。
開く
後で
ホーム画面の空いている場所を長押しして「ウィジェット」をタップしてください
ダークまたはライト
文字盤
フリップ
計器
地平線
快晴
晴れ
一部曇り
曇り
霧
霧雨
雨
雪
にわか雨
雷雨
チャコール
ラグーン
ル・マン
ノルド
アール・デコ
マイアミ
モカ
ブダペスト
ゴッホ
抹茶
暗号資産
すべて
検索
アプリと同じ
見つかりませんでした
タップで開くアプリ
時計
価格
選択
ウィジェットの設定
ホーム画面
ウィジェットごとにコイン、チャート、都市を選べます
現在地
都市
都市名
インターネットに接続していません
天気のアニメーション
''')
add('ko', '한국어', '''
매트 시계
시계, 현재 위치의 날씨, 암호화폐 가격
테마
위젯
추가
언어
휴대전화와 같게
위젯 배경 투명도
내 위치의 날씨 표시
백그라운드에서 위치 업데이트
날씨
비트코인
불러오는 중
위치 정보 필요
탭하세요
내 주변
백그라운드 위치
이동할 때 위젯이 도시를 자동으로 바꾸게 하려면 설정에서 ‘%s’을(를) 선택하세요. 위치는 약 1km 단위로 반올림되며 날씨(Open-Meteo)와 도시 이름에만 사용됩니다.
열기
나중에
홈 화면의 빈 곳을 길게 누른 다음 ‘위젯’을 탭하세요
어둡게 또는 밝게
다이얼
플립
계기판
지평선
맑음
대체로 맑음
구름 조금
흐림
안개
이슬비
비
눈
소나기
뇌우
차콜
라군
르망
노르드
아르데코
마이애미
모카
부다페스트
반 고흐
말차
암호화폐
전체
검색
앱과 동일
결과 없음
탭하면 열리는 앱
시계
가격
선택
위젯 설정
홈 화면
위젯마다 코인, 차트, 도시를 따로 선택할 수 있습니다
내 위치
도시
도시 이름
인터넷에 연결되어 있지 않습니다
날씨 애니메이션
''')

for tag, (name, rows) in T.items():
    assert len(rows) == len(KEYS), (tag, len(rows), len(KEYS))
    assert all(r.strip() == r and r for r in rows), tag
    assert rows[KEYS.index('why')].count('%s') == 1 and sum(r.count('%') for r in rows) == 1, tag
if __name__ == '__main__': print(len(T), 'languages,', len(KEYS), 'texts each')
