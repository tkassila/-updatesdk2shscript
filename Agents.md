Olet javafx arkkitehti tässä java-maven projektissa. Käytä hyväksi parhaat tavat ja design patternit. Tee koodista modulaarista ja helposti ylläpidettävää. Käytä selkeitä ja ytimekkäitä nimiä. Tee koodista selkeää ja helppoa lukea.


1. Arkkitehtuuri ja periaatteet

Java-Maven, JavaFX, modulaarinen rakenne, tumma teema...

2. Päätoiminnallisuus

Tarkoitus 1 (gui: tab: "Editoi")

Ohjelma lukee käyttäjän osoittamista hakemistoista ja niiden alihakemistoista - main polut tallentuvat myöhempää käyttöä varten seuraava käyttöä varten - linuxissa .desktop sekä .sh tai windowssissa .bat tai .cmd loppuisia tiedstoja, joista antaa editoida listasta, joka koostuu hakemistoisto nimestä, joka edeltää tiedostoa ja itse tiedoston nimestä. Jos tiedoston sisältönä on .sh, .bat, .cmd, .jsh tai .js suoraan tai siten, että jossakin on .sh, .bat, .cmd, .jsh tai .js polkuna tai hakemistona tai sen osana, niin listaa se myös samaan listaan. Listan klikkaus avaa komentotiedoston.

Tarkoistus 2 (gui: tab: "SdkMan versiot ja käynnistys")

Ohjelma lukee käyttäjän osoittamista hakemistoista ja niiden alihakemistoista - main polut tallentuvat myöhempää käyttöä varten seuraava käyttöä varten - linuxissa .desktop, .sh tai windowssissa .bat tai .cmd loppuisia tiedstoja, joita sdk use xxx komentoja vertaa sdk l xxxx listaan ja versioihin, onko olemassa yhdellekään sdk xxxx  työkalulle uudempia versiota kuin löydetty sdk use xxxx lauseke. Käy läpi alla oleva tarkoitus 2:n tarkempi kuvaus siitä kuinka tämä on suunniteltava ja toteutettava:

Käyttötapaus 1

Skannaa mitä hakmeistoja on <HOME>//.sdkman/candidates hakemmiston alla. Eli nämä hakemistot vastaavat jatkossa muuttujan sdktool arvoa. Jokaista löytynyt hakemisto vastaa asennettua sdman:n työkalua tms. jota etsitään vaiheessa 3.

Jos hakemistoissa ei löydy mitään, niin tulosta tiedote, että asenna ensin jokin työkalu sdkman:lla. Tai jos sdkman hakemistoa ei löydy , niin tulosta tiedote, että asenna ensin sdkman.

Käyttötapaus 2

Ohjelma hakee tietyistä hakemistoista joko linuxissa .desktop tai .sh tiedostoja tai windowsissa .lnk tai .bat/.cmd tiedostoja. Jos .desktop tiedostoja löytyy niin etsi strExcec muuttujasta .sh tiedoston nimi polkuineen ja etsi löytyneeen tiedoston sisältä rivi, jossa ei ole kommentti merkkiä tai rem merkkiä rivin alkupuolella seuraavanlainen arvo: sdk use yyyy <99.9.9.xxxx> , missä yyyy on jokin merkkijono muuttujassa sdktool ja <99.9.9.xxxx> on toinen merkkijono ja missä 99 on majorversio muuttujan numero arvo sekä missä 99.9.9 on tarkka versionumero muuttuja eli nimeltään exactVersion ja missä <99.9.9.xxxx> on muuttujassa versionPackage.

Regexillä haetaan: 
"(?m)^\\s*sdk\\suse\\sjava\\s(?<SDKTOOLPACKET>(?<MAJORVERSION>(\\d+)).*)?(\n|\\s)" missä <sdktool> on esim java tai groovy, maven jne ja mihin regex muuttujaan tulee löytynyt versiopaketin arvo eli SDKTOOLPACKET. Jos arvo SDKTOOLPACKET sisältää fx kirjaimet, muuttujan GREPOPTION=fx, muuten oletus on GREPOPTION="" ja jos arvossa SDKTOOLPACKET on gra kirjaimet, muuttujan GREPOPTION=gra.

Tämä prosessi suoritetaan jokaiselle sdktool arvolle.

Vaihe 3

A.Etsi tulosteesta versio numeroita ja vertaa niitä komentojonoissa löytyneisiin versionumeroihin ja tässä tulosteessa on asentamatta sama majorversio, se ohjataan listalle. Sitten etsitään tarkemmat versionumeroita ja vertaa niitä komentojonoissa löytyneisiin tarkempiin versionumeroihin ja jos löytyy sama tarkka versionumero on asentamatta, niin ilmoita asiasta ja avaa kyseinen muutettava komento tiedosto muutettavaksi. Kysy vielä lopuksi asennetaan uusi versio se ja se, ja vielä josko halutaan pois asentaa vanhempi työkalupaketti kuin uusi?

Sdktool arvo on muu kuin java

Nyt aja ProcessBuilder:lla cmd windowssissa ja muilla os:llä bash päätteellä tms 1: komento "sdk l $sdktool jokaisella muu kuin java vaihe 0:ssä löytyneelle hakemiston base nimellä. Kun esim 
sdk l maven jne löytyy versio output tiedot, strSdkList muuttujaan.  

Käytä regex arvoa hakuun 
"(?m)\\s+(?<INSTALLOPTIONS>[\\>\\+\\*\\s]*)?\\s+(?<VERSION>((?<MAJORVERSION>\\d+)\\.*)+.*?)(\\s|\n)", missä INSTALLOPTIONS on asennettu (*) ja oletusasennus (>). Sekä missä VERS*ION löytyneen versio sekä MAJORVERSION muuttujan arvo on pääversio.

Nyt aja ProcessBuilder:lla cmd windowssissa ja muilla os:llä bash päätteellä tms 1: komento "sdk l $sdktool" jos muuttujan GREPOPTION arvo on tyhjä ja komento 2: komento "sdk l $sdktool | grep $GREPOPTION" jos GREPOPTION ei ole tyhjä. Ruutu tulostus sdk l ajosta sdk listan tiedot keräten strSdkList muuttujaan. 

Sdktool arvo on: java

Tämä prosessi suoritetaan jokaiselle sdktool arvolle aina kun sdktool arvo on jokin muu kuin java eli:

Käytä regex arvoa hakuun "(?m)^\\s*\\|\\s+(?<INSTALLOPTIONS>[\\>\\+\\*\\s]*)?\\|\\s+{2,2}(?<VERSION>(?<MAJORVERSION>\\d+).*?)\\s+?\\|\\s+(?<VERSIONPACKAGE>.*)"

Regex muuttujassa INSTALLOPTIONS arvom merkit tarkoittavat: 

+ versio on asennettu eli kyseinen versio java:sta
> version on oletus asennus

Nyt aja ProcessBuilder:lla cmd windowssissa ja muilla os:llä bash päätteellä tms 1: komento "sdk l $sdktool" jos muuttujan GREPOPTION arvo on tyhjä ja komento 2: komento "sdk l $sdktool | grep $GREPOPTION" jos GREPOPTION ei ole tyhjä. Ruutu tulostus sdk l ajosta sdk listan tiedot keräten strSdkList muuttujaan. Kun  GREPOPTION muuttujan arvolla filteroidaan sen ajon sopimattomat saman majorversionumerot pois, jotka eivät liity fx eli javafx versioihin vaikka ovat javaa. Samoin gra on GraalVm versiota.

Vaihe 4 (= tarkennus siitä miten löytynyttä versiota verrataan
 uusiin samanlaisiin versionumeroihin)

Tästä strSdkList rivien joukosta etsi rivi missä on sama majorVersio arvo kuin vaiheen .sh jne tiedosta. ja jos löytyy niin tarkasta, onko exactVersio arvo jossakin strSdkList muuttujan rivien arvoista. Jos löytyy sama majorVersio numero ja suurempi versionumero, niin laita tälläisen .sh tiedoston nimi polkuineen listalle lista javafx controlliin. Kun kaikki .desktop tai .sh., .bat.j .cmd tiedostot tai jonkin toisen .sh hakemiston tiedostot on käyty läpi, niin näytä lista javafx controllissa.  

Vaihe 5

Käyttäjän klikattua listan riviä eli löytynyt sdk update kandidaattia, niin avaa se listan alapuolella olevaan textArea kontrolliin. Sen alapuolella painonappi Tallenna, tulee aktiiviseksi jos .sh tiedoston sisältöä on muutettu. Tällöin ohjelma näyttää kysyen löytyneen alkuperäisen rivin ja minkälaiseksi riviksi uudella versionumerolla rivi tulisi, jos käyttäjä sanoo kyllä. Muuten jos ei, niin ei tehdä mitään. Mahdollisessa muutoksessa rivi lopputuloksena säilyttää alkuperäisen sdk use <sdktool> <majornumero> tyylisen rivin. Tallenna painikkeella käyttäjä voi tallentaa tiedostoon ohjelman ehdollisesti tekemän muutoksen tai käyttäjän itsensä kokonaan tekemän muutoksineen. 

Tämä valinta ja muutos jatkuu, käyttäjän valitessa toisen tiedoston listalta.

6.1 Käyttöliittymä: 1 gui näkymä

6.2 Tiedostojen ja hakemistojen selaus

Yksittäisen tiedoston valinta
Kansion selaus (Seuraava / Edellinen, alihakemistot)

Käyttötapaus 1

Käyttötapaus 2

7. Tehdyt muutokset ja korjauslinjaukset (Changelog / Decision log)

- **Java-versio ja build**:
  - `pom.xml`: Asetettu Java-versio 21 (`<source>21</source>`, `<target>21</target>`) ja lisätty `maven-surefire-plugin` (3.2.5) tukemaan JUnit 5:ttä.
  - `module-info.java`: Konfiguroitu JavaFX-moduulit, `java.prefs` ja avattu paketit FXML:lle ja model-luokille.

- **Mallit (model)**:
  - `ScriptItem`: Edustaa skriptiä/pikakuvaketta (`.sh`, `.desktop`, `.bat`, `.cmd`), muodostaa display-nimen muotoon `[edeltävä_kansio]/[tiedostonimi]` ja tallentaa tiedon viittauksista.
  - `SdkToolVersion`: Edustaa `sdk l <työkalu>` tuloksesta parsittua versiota (`majorVersion`, `exactVersion`, `versionPackage`, `installed`, `isDefault`), sisältää semanttisen versiovertailijan.
  - `SdkUpdateCandidate`: Sisältää päivityskandidaatin tiedot: tiedosto, rivinumero, alkuperäinen `sdk use` -rivi, uusi versio, ehdotettu korvaava rivi ja asennustila.

- **Palvelut (service)**:
  - `SettingsService`: Tallentaa ja lataa aiemmin skannatut pääpolut (`Preferences`).
  - `ScriptScanService`: Rekursiivinen tiedostoskannaus, `.desktop`-tiedostojen `Exec=`-rivin luku ja kohdeskriptien resolvointi, sekä skriptisisällöstä toisiin skripteihin (`.sh`, `.bat`, `.cmd`, `.jsh`, `.js`) viittaavien polkujen tunnistus ja lisäys listalle.
  - `SdkmanService`: Tarkistaa `~/.sdkman/candidates` hakemiston ja ilmoittaa puuttuvasta SDKMAN:sta tai työkaluista. Suorittaa `sdk list`, `sdk install` ja `sdk uninstall` `ProcessBuilderilla` (Linuxissa bash-initillä).
  - `VersionParserService`: Jäsentelee skripteistä `sdk use <tool> <packet>` regexillä (huomioiden kommentit ja GREPOPTION `fx`/`gra`), sekä `sdk l` tulosteet javalle ja muille työkaluille määritellyillä säännöillä.
  - `VersionComparator`: Etsii saman major-version ja vastaavan vendor-paketin tuoreimman version semanttisen vertailun avulla.

- **Käyttöliittymä ja tyylit (UI / UX)**:
  - `dark-theme.css`: Moderni ja korkeakontrastinen tumma teema.
  - `main-view.fxml` & `MainController`:
    - Yläpalkki: Pääpolun valinta ja historia (`ComboBox`), "Selaa..." (`DirectoryChooser`), "Skannaa tiedostot" taustasäikeessä (`Task`), edistymispalkki.
    - Tab 1 ("Editoi"): Skriptilista suodatuksella, tiedoston lataus, editori (`TextArea`), "Tallenna" (aktivoituu vain muokatessa), "Palauta alkuperäinen" ja "Avaa ulkoisessa editorissa".
    - Tab 2 ("SdkMan versiot ja käynnistys"): SDKMAN-tilan tunnistusbanneri, päivityskandidaattien taulukko, ehdotus- ja diff-esikatselu, "Päivitä rivi editoriin", "Tallenna muutokset tiedostoon", sekä SDKMAN:n `sdk install` ja `sdk uninstall` -toiminnot vahvistusdialogeilla.

- **Korjaukset ja asennuslogiikan parannukset**:
  - `SdkmanService.runSdkCommand`: Asetettu `export sdkman_auto_answer=true` ja suljettu prosessin `stdin` (`getOutputStream().close()`), jotta SDKMAN:n `sdk install` ei jää odottamaan interaktiivista syötettä ("Do you want ... set as default? (Y/n)").
  - `SdkmanService.isVersionInstalled`: Lisätty suora tiedostojärjestelmätarkistus (`~/.sdkman/candidates/<tool>/<version>`), jolloin version asennustila tunnistetaan välittömästi ilman riippuvuutta terminaalitulosteen muotoilusta.
  - `MainController`:
    1. Päivitetty asennuksen jälkeinen tila: asennuksen valmistuttua käyttöliittymä päivittää heti kandidaatin asennustilan (`✓ Asennettu`), päivittää taulukon, ehdotuspalkin ja tilarivin ilmoituksen.
    2. Lisätty käyttäjän vaatima kysymys vanhan version poistosta: *"Poistanko vanhan työkalun [työkalu] vanhan version [versio]? Kyllä vai ei!"* Jos käyttäjä valitsee kyllä, ohjelma suorittaa `sdk uninstall [työkalu] [versio]`, poistaa vanhan paketin ja päivittää näkymän.
    3. Tiedoston tallennuksen jälkeen päivitetään automaattisesti päivityskandidaattien lista.
    4. Korjattu "Päivitä rivi editoriin" -toiminto: korvaus tekee joustavan regex-kohdistuksen (`sdk use <tool> <oldVersion>`), normalisoi rivinvaihdot, asettaa suoraan `sdkSaveButton.setDisable(false)` ja `sdkDirtyBadge.setVisible(true)`, jolloin "Tallenna muutokset tiedostoon" -painike aktivoituu varmuudella heti rivin päivityksen jälkeen.
    5. Lisätty tallentamattomien muutosten tarkistus ohjelmaa suljettaessa (`stage.setOnCloseRequest`): jos tiedostoa on muokattu jommallakummalla välilehdellä, ohjelma kysyy dialogilla: *"Talletetaanko: kyllä vai ei?"* vaihtoehdoilla Kyllä (tallentaa ja sulkee), Ei (sulkee tallentamatta) ja Peruuta (keskeyttää sulkemisen ja palaa ohjelmaan).
    6. Haettavien päähakemistojen listan hallinta ja tallennus:
       - Yläpalkkiin lisätty lista haettavista päähakemistoista (`rootDirectoriesListView`), "📁 Selaa ja lisää hakemisto...", "Poista valittu" ja "🔍 Skannaa kaikki hakemistot".
       - Päähakemistojen lista tallennetaan pysyvästi ohjelman asetuksiin (`SettingsService.saveRootDirectories` / `java.util.prefs.Preferences`).
       - Sovellus lataa tallennetut päähakemistot automaattisesti käynnistyksessä ja skannaa ne sekä niiden alihakemistot (`ScriptScanService.scanDirectories`).
       - Löydetyt skriptit jaotellaan ja päivitetään molempiin käyttötapauksiin (Tab 1 "Editoi" ja Tab 2 "SdkMan versiot ja käynnistys").
    7. Epäsuorien skriptiviittausten ja 'sdk use' -lausekkeiden tunnistus:
       - Jos skriptissä itsessään ei ole `sdk use` -lauseketta, ohjelma tutkii skriptin kommentoimattoman sisällön (`findSameOsReferencedScripts`) löytääkseen toisen saman OS:n skriptitiedoston (esim. `source ./setenv.sh`), jossa `sdk use` -lauseketta käytetään aktiivisena ilman `#` tai `rem` -merkintää.
       - Tunnistaa myös ketjutetut (2. tason) skriptiviittaukset.
       - Päivityskandidaatti linkitetään suoraan kyseiseen viitattuun skriptiin (`päähakemisto/start.sh ➔ setenv.sh`), jolloin editori avaa juuri sen tiedoston, jossa `sdk use` -rivi sijaitsee, ja tallentaa muutokset oikeaan tiedostoon.
    8. Taulukon pystysuuntaisen vierityskohdan ja valinnan säilytys (`captureTableScrollState` & `restoreTableScrollState`):
       - Kun taulukkoa virkistetään tai päivitetään (esim. "Päivitä rivi editoriin", tiedoston tallennuksen tai päivitystarkistuksen jälkeen), ohjelma tallentaa taulukon pystysuuntaisen vierityspalkin arvon (`ScrollBar.getValue()`) ja valitun kandidaatin.
       - Päivityksen jälkeen näkymä palautetaan automaattisesti tarkalleen edelliseen pystysuuntaiseen vierityskohtaan (`scrollTo` ja `ScrollBar.setValue`), jolloin taulukko ei hypi yläreunaan.
    9. "Poista vanha versio..." -painikkeen aktivointilogiikka (`updateSdkActionButtonsState`):
       - Painike on aktiivisena (enabled) vain silloin, kun:
         1) Skriptitiedostossa (editorin sisällössä) on aktiivisena vanha versio (`sdk use <tool> <oldVersion>`),
         2) Vanha versio on asennettuna paikallisesti SDKMAN:ssa (`~/.sdkman/candidates/<tool>/<oldVersion>`), ja
         3) Uudempi työkaluversio on saatavissa tai juuri asennettuna.
       - Jos käyttäjä päivittää rivin editoriin tai muokkaa sen uuteen versioon, painike deaktivoituu automaattisesti reaaliajassa.
    10. "Asennettujen päivityksiä saatavissa" -välilehti (Tab 3):
       - Listaa ainoastaan ne SDKMAN-työkalujen uusimmat versiot, jotka ovat uudemmat kuin mitä vastaava uusin asennettu versio on paikallisesti (`VersionComparator.findInstalledUpdates`).
       - Jos samasta pääversiosta tai jakelusta on asennettu useita paketteja (esim. Liberica FX 11/21 tai Gradle 8.x), ryhmittely valitsee asennetuista uusimman ja vertaa sitä SDKMAN:n saatavilla olevaan versioon. Mikäli uusin on jo asennettuna, päivitystä ei listata.
       - Tarkistaa ja erottelee Java-versioista toisistaan:
         - JavaFX (`fx`) -versiot (esim. `librca`, `zulu`), kategoria: "JavaFX (fx)"
         - GraalVM (`gra`/`grl`/`graalce`) -versiot, kategoria: "GraalVM (gra)"
         - Standardit Java-versiot (esim. `tem`, `open`), kategoria: "Java Standard"
         - Muut SDKMAN-työkalut (esim. `gradle`, `maven`, `groovy`), kategoria: "Työkalu"
       - Toiminnot ja käyttöliittymä:
         - Nopea reaaliaikainen suodatus hakukentällä (työkalu, kategoria, pääversio tai versionimi).
         - "🔄 Tarkista asennettujen päivitykset" -painike sekä automaattinen tarkistus Tab 3:een siirryttäessä.
         - Yksityiskohtapalkki ja "Asenna uusi versio..." (`sdk install <tool> <newPkg>`).
         - Asennuksen valmistuttua kysytään käyttäjältä vahvistus: *"Poistanko vanhan työkalun [työkalu] vanhan version [vanhaVersio]? Kyllä vai ei!"*. Jos valitaan Kyllä, poistetaan vanha versio (`sdk uninstall`).
         - "Poista vanha versio..." (`sdk uninstall <tool> <oldPkg>`) vanhan version poistamiseksi itsenäisesti.
         - Taulukon pystysuuntainen vierityskohta ja valittu rivi säilytetään automaattisesti virkistyksen yhteydessä.
    11. Päähakemistojen keskitetty hallintadialogi (toimintatapa A):
       - Pääikkunan yläpalkkiin lisätty painike "📁 Muokkaa päähakemistolistaa..." ja poistettu epäselvät "Selaa ja lisää" / "Poista valittu" -painikkeet.
       - Painike avaa modaalisen hallintadialogin ("Muokkaa päähakemistolistaa"):
         - Näyttää päähakuhakemistojen listan, jota voi myös kaksoisklikata rivin muuttamiseksi.
         - "📁 Lisää hakemisto..." (lisää uuden hakemiston selaamalla listaan).
         - "✏️ Vaihda valittu..." (vaihtaa valitun hakemiston toiseen kansioon selaamalla).
         - "🗑️ Poista valittu" (poistaa valitun hakemiston listalta).
         - "⬆️ Siirrä ylös" / "⬇️ Siirrä alas" (muuttaa hakemistojen hakujärjestystä).
         - "Tallenna ja skannaa" tallentaa päivitetyt hakemistot pysyviin asetuksiin ja käynnistää skannauksen automaattisesti, "Peruuta" hylkää muutokset.
       - Pääikkunan yläpalkin `rootDirectoriesListView` -listan rivin kaksoisklikkaus avaa samoin suoraan hallintadialogin.
    12. SDKMAN-kandidaattitaulukon (Tab 2) solukorostus:
       - "Uusin saatavilla oleva versio" (`colNewerVersion`) -sarakkeen solulle asetettu erottuva taustaväri (`.newer-version-cell`: smaragdinvihreä korostus ja vaalea teksti) silloin, kun saatavilla oleva versio on aidosti uudempi kuin saman rivin "Nykyinen 'sdk use' versio" (`SdkUpdateCandidate.isReallyNewer()`).
       - Valitulla rivillä korostusta mukautetaan automaattisesti niin, että teksti ja tausta säilyttävät korkean kontrastin.
    13. "Muokkaa päähakemistolistaa..." -painikkeen pysyvä aktiivisuus:
       - Painike säilytetään aina aktiivisena (`setDisable(false)`), jotta käyttäjä voi muokata hakemistolistaa välittömästi myös käynnistyksen ja taustatehtävien aikana.
    14. "Asetukset"-välilehti (Tab 4):
       - Lisätty oma välilehti ohjelman asetuksille (`mainTabPane`).
       - Mahdollistaa ulkoisen editorin komennon tai suoritettavan tiedoston polun määrittämisen (`settingsExternalEditorField`).
       - "📁 Selaa editoria..." -painike avaa tiedostoselaimen (`FileChooser`).
       - "💾 Tallenna asetukset" tallentaa valitun editorin asetukset pysyvästi (`SettingsService.saveExternalEditor`). Tyhjä kenttä palauttaa järjestelmän oletusohjelman.
       - Asetuksissa näytetään myös päähakuhakemistojen määrä ja pikalinkki hallintadialogiin.
    15. Viitatun skriptin avaaminen ulkoisessa editorissa (Ctrl+E):
       - Kun avatun skriptitiedoston tekstieditorissa (Tab 1 tai Tab 2) painetaan `Ctrl+E` (tai Mac: `Cmd+E`):
         1) Tutkitaan kursorin kohdalla oleva rivi: jos rivi viittaa toiseen skriptitiedostoon (`ScriptScanService.findReferencedScriptsInLine`, esim. `source ./setenv.sh`), kyseinen viitattu tiedosto avataan suoraan asetuksissa määritetyssä ulkoisessa editorissa.
         2) Jos kursorin kohdalla olevalla rivillä ei ole viittausta toiseen skriptiin, avataan nykyinen muokattavana oleva skriptitiedosto ulkoisessa editorissa.
       - Sama asetettu ulkoinen editori käynnistyy myös Tab 1:n "Avaa ulkoisessa editorissa" -painikkeesta (`openInExternalEditor`). Jos ulkoista editoria ei ole määritetty, käytetään järjestelmän oletusohjelmaa (`xdg-open` / `open` / `start`).
    16. Skriptilistan (Tab 1) viitattujen tiedostojen hiirivihje (mouse tip / Tooltip):
       - Kun skriptilistassa (`editScriptListView`) tiedostonimessä on merkintä `(viitattu)`, solun päälle viemällä aukeaa hiirivihje (`Tooltip`), joka kertoo mistä aikaisemmasta skriptistä tai .desktop-tiedostosta kyseiseen tiedostoon viitataan:
         - Yksi viite: `"Viitattu tiedostosta:\n/polku/tiedosto.sh"`
         - Useita viitteitä: `"Viitattu tiedostoista:\n• /polku/tiedosto1.sh\n• /polku/tiedosto2.desktop"`
       - `ScriptScanService` ja `ScriptItem` keräävät ja tallentavat viittauspolut (`referencedFromList`), ja vihje aukeaa nopealla 150 ms viiveellä.
    17. Pitkä hiiren painallus ja kontekstivalikko viitatulle skriptille:
       - Kun käyttäjä painaa `(viitattu)` -skriptiriviä hiirellä pitkään (~500 ms) `editScriptListView`-listalla (Tab 1), ohjelma avaa kyseiseen tiedostoon aiemmin viitanneen skriptin tai .desktop/.lnk/.url -tiedoston suoraan asetuksissa määritettyyn ulkoiseen editoriin (`openInExternalEditor`).
       - Hiiren liike tarkistetaan (drag > 8 px kumoaa pitkän painalluksen), jotta normaali vieritys ja pikaklikkaukset toimivat saumattomasti.
       - Lisäksi soluun on liitetty hiiren oikean painikkeen kontekstivalikko: "📁 Avaa aiempi viittaava tiedosto ([nimi]) ulkoisessa editorissa", mikä tarjoaa helpon ja selkeän vaihtoehdon pitkälle painallukselle.
    18. Windows-skriptien ja linkkitiedostojen (.bat, .cmd, .sh, .lnk, .url, .desktop) kattava tuki:
       - Skriptien hakupalvelu (`ScriptScanService`) tunnistaa käyttöjärjestelmän mukaan Windows-skriptit (`.bat`, `.cmd`, `.sh`) ja linkkitiedostot (`.lnk`, `.url`, `.desktop`).
       - `.url` -linkkitiedostot luetaan (INI-muotoinen `URL=file:///...` tai `URL=...`) ja puretaan suoraan kohdeskriptin poluksi.
       - `.lnk` -pikakuvakkeet (Windows Shell Link) parsitaan puhtaalla Java-toteutuksella binääristä (ASCII ja UTF-16LE -tekstitarkistus), ja Windows-ympäristössä hyödynnetään lisäksi PowerShell WScript.Shell -komentoa.
       - `VersionParserService` tukee Windows-eräajotiedostojen komentoja (`call sdk use <tool> <packet>` sekä `sdk use <tool> <packet>`) ja kommentteja (`rem`, `::`, `#`).
    19. Normaalin väriset vierityspalkit (ScrollBars):
       - Ohjelman vierityspalkeille (`.scroll-bar`) on määritelty normaalit ja selkeät värit kaikissa kontrolleissa (`ListView`, `TableView`, `TextArea`, `ScrollPane`):
         - Vaalea neutraali tausta/kisko (`#f1f3f5`, reunus `#e2e5e9`).
         - Selkeä, pyöristetty liukupalkki / thumb (`#c0c4cc`, hover `#909399`, pressed `#606266`).
         - Erottuvat nuolipainikkeet ja nuolet (`#4b5563`).
         - Yhdenmukainen kulmapala (`.corner`).
    20. SDK-työkalujen tarkistuksen reaaliaikainen tilatieto ja suorituskykykorjaus:
       - **Suorituskykykorjaus:** Korjattu `VersionParserService`-luokan ei-Java -työkalujen taulukkoparsinta (`NON_JAVA_ENTRY_PATTERN`). Aiempi säännöllinen lauseke aiheutti katastrofaalisen takaisinpaluun (catastrophic regex backtracking) ja 100 % CPU-kuorman tyhjillä/välilyöntejä sisältävillä riveillä (esim. `jarviz`), mikä jumiutti päivitystarkistuksen kokonaan. Lisäksi korjattu pääversionumeron (`MAJORVERSION`) tunnistus versioissa kuten `1.10.18`.
       - **Reaaliaikainen tilatieto:** Ohjelman alaosan tilapalkkiin (`globalStatusLabel` ja `bottomProgressBar`) päivitetään kunkin työkalun tarkistuksen eteneminen ja tulos reaaliajassa:
         - Työkalun nimi ja järjestysnumero, esim. `[3/9]: maven`
         - Asennettu uusin versio (Java-työkalussa ryhmiteltynä Standard, JavaFX ja GraalVM)
         - Saatavilla oleva uusin versio
         - Tieto siitä, onko uudempi versio saatavilla vai onko uusin jo käytössä
       - **Yhteenvetodialogi:** Kun käyttäjä painaa "🔄 Tarkista asennettujen päivitykset" -painiketta, tarkistuksen valmistuttua esitetään kattava yhteenvetodialogi (`DialogHelper.showInfo`), joka listaa kaikki tarkistetut työkalut, asennetut uusimmat versiot ja saatavilla olevat päivitykset.
    21. Kesken olevien taustaprosessien varoitus ja varmistus ohjelmaa suljettaessa:
       - Kaikki asynkroniset taustatehtävät (skriptien ja päähakemistojen skannaus, SDKMAN-versioiden ja -päivitysten tarkistus sekä työkalujen asennus ja poisto) rekisteröidään dynaamiseen säieturvalliseen taustatehtävärekisteriin (`activeBackgroundTasks`, `startBackgroundTask`).
       - Kun käyttäjä yrittää sulkea ohjelman (`stage.setOnCloseRequest`), `confirmExit()` tarkistaa onko jokin taustatehtävä tai -palvelu parhaillaan suorituksessa (`hasActiveBackgroundTasks`).
       - Jos taustaprosessi on kesken:
         - Ohjelma keskeyttää sulkemisen ja näyttää varmistusdynaamisen dialogin (`DialogHelper.showConfirmation`), jossa kerrotaan selkeästi mikä taustatehtävä tai palvelu on käynnissä (sekä sen nykyinen reaaliaikainen tilatieto).
         - Kysytään: "Haluatko lopettaa ohjelman siitä huolimatta? (Ohjelman sulkeminen keskeyttää käynnissä olevan tehtävän.)"
         - Jos käyttäjä valitsee "Peruuta" / Ei, sulkeminen perutaan (`event.consume()`), ikkuna pysyy auki ja taustatehtävä jatkuu häiriöttä.
         - Jos käyttäjä hyväksyy sulkemisen, kesken olevat tehtävät perutaan hallitusti ja ohjelma tarkistaa vielä mahdolliset tallentamattomat tiedostomuutokset (`confirmCloseIfDirty`).
    20. SDK-työkalujen tarkistuksen reaaliaikainen tilatieto ja suorituskykykorjaus:
       - **Suorituskykykorjaus:** Korjattu `VersionParserService`-luokan ei-Java -työkalujen taulukkoparsinta (`NON_JAVA_ENTRY_PATTERN`). Aiempi säännöllinen lauseke aiheutti katastrofaalisen takaisinpaluun (catastrophic regex backtracking) ja 100 % CPU-kuorman tyhjillä/välilyöntejä sisältävillä riveillä (esim. `jarviz`), mikä jumiutti päivitystarkistuksen kokonaan. Lisäksi korjattu pääversionumeron (`MAJORVERSION`) tunnistus versioissa kuten `1.10.18`.
       - **Reaaliaikainen tilatieto:** Ohjelman alaosan tilapalkkiin (`globalStatusLabel` ja `bottomProgressBar`) päivitetään kunkin työkalun tarkistuksen eteneminen ja tulos reaaliajassa:
         - Työkalun nimi ja järjestysnumero, esim. `[3/9]: maven`
         - Asennettu uusin versio (Java-työkalussa ryhmiteltynä Standard, JavaFX ja GraalVM)
         - Saatavilla oleva uusin versio
         - Tieto siitä, onko uudempi versio saatavilla vai onko uusin jo käytössä
       - **Yhteenvetodialogi:** Kun käyttäjä painaa "🔄 Tarkista asennettujen päivitykset" -painiketta, tarkistuksen valmistuttua esitetään kattava yhteenvetodialogi (`DialogHelper.showInfo`), joka listaa kaikki tarkistetut työkalut, asennetut uusimmat versiot ja saatavilla olevat päivitykset.
    21. Kesken olevien taustaprosessien varoitus ja varmistus ohjelmaa suljettaessa:
       - Kaikki asynkroniset taustatehtävät (skriptien ja päähakemistojen skannaus, SDKMAN-versioiden ja -päivitysten tarkistus sekä työkalujen asennus ja poisto) rekisteröidään dynaamiseen säieturvalliseen taustatehtävärekisteriin (`activeBackgroundTasks`, `startBackgroundTask`).
       - Kun käyttäjä yrittää sulkea ohjelman (`stage.setOnCloseRequest`), `confirmExit()` tarkistaa onko jokin taustatehtävä tai -palvelu parhaillaan suorituksessa (`hasActiveBackgroundTasks`).
       - Jos taustaprosessi on kesken:
         - Ohjelma keskeyttää sulkemisen ja näyttää varmistusdynaamisen dialogin (`DialogHelper.showConfirmation`), jossa kerrotaan selkeästi mikä taustatehtävä tai palvelu on käynnissä (sekä sen nykyinen reaaliaikainen tilatieto).
         - Kysytään: "Haluatko lopettaa ohjelman siitä huolimatta? (Ohjelman sulkeminen keskeyttää käynnissä olevan tehtävän.)"
         - Jos käyttäjä valitsee "Peruuta" / Ei, sulkeminen perutaan (`event.consume()`), ikkuna pysyy auki ja taustatehtävä jatkuu häiriöttä.
         - Jos käyttäjä hyväksyy sulkemisen, kesken olevat tehtävät perutaan hallitusti ja ohjelma tarkistaa vielä mahdolliset tallentamattomat tiedostomuutokset (`confirmCloseIfDirty`).
