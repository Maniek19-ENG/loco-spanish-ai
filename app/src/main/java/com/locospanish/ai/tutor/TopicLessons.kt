package com.locospanish.ai.tutor

import com.locospanish.ai.model.*
import java.text.Normalizer
import java.util.Locale

data class LessonWord(val es: String, val pl: String)
data class TopicPlan(val words: List<LessonWord>, val stages: String, val advanced: String)

object TopicLessons {
    /** Jedno pytanie rozmówcy i przykładowa odpowiedź ucznia, w której pada ćwiczone słowo. */
    data class Step(val word: LessonWord, val question: String, val questionPl: String, val answer: String, val answerPl: String)
    private val steps = LinkedHashMap<String, List<Step>>()
    private val phrases = HashMap<String, List<LessonWord>>()
    private val roles = HashMap<String, String>()

    /** Hasło=znaczenie=pytanie=po polsku=odpowiedź=po polsku. Osobno zwroty na poziom B1 i wyżej. */
    private fun plan(id: String, role: String, basic: String, higher: String, advanced: String): Pair<String, TopicPlan> {
        val list = basic.trim().lines().map { line -> val f = line.trim().split("="); Step(LessonWord(f[0], f[1]), f[2], f[3], f[4], f[5]) }
        steps[id] = list; roles[id] = role
        phrases[id] = higher.split(";").map { val (es, pl) = it.split("="); LessonWord(es, pl) }
        return id to TopicPlan(list.map { it.word }, role, advanced)
    }

    val plans: Map<String, TopicPlan> = mapOf(
        plan("hotel", "recepcjonista w hotelu", """la reserva=rezerwacja=¿Tiene una reserva?=Czy ma pan rezerwację?=Sí, tengo una reserva.=Tak, mam rezerwację.
una noche=jedna noc=¿Cuántas noches?=Ile nocy?=Solo una noche.=Tylko jedna noc.
el pasaporte=paszport=¿Me deja su pasaporte?=Poproszę paszport.=Aquí está mi pasaporte.=Oto mój paszport.
la habitación=pokój=¿Qué habitación quiere?=Jaki pokój pan chce?=Una habitación tranquila.=Spokojny pokój.
la llave=klucz=¿Necesita algo más?=Potrzebuje pan czegoś jeszcze?=Sí, necesito la llave.=Tak, potrzebuję klucza.
el desayuno=śniadanie=¿Tiene alguna pregunta?=Ma pan jakieś pytanie?=¿A qué hora es el desayuno?=O której jest śniadanie?""",
            "cambiar la fecha=zmienić datę;hay demasiado ruido=jest za głośno;una habitación más tranquila=spokojniejszy pokój;no estoy satisfecho=nie jestem zadowolony", "Zmień termin rezerwacji, wyjaśnij problem z pokojem i uzgodnij rozwiązanie."),
        plan("bar", "barman", """una bebida=napój=¿Qué quiere tomar?=Co podać?=Quiero una bebida fría.=Chcę zimny napój.
la cerveza=piwo=¿Una cerveza o un vino?=Piwo czy wino?=Una cerveza, por favor.=Piwo proszę.
el agua=woda=¿Quiere agua también?=Chce pan też wodę?=Sí, un agua, por favor.=Tak, wodę proszę.
sin hielo=bez lodu=¿Con hielo o sin hielo?=Z lodem czy bez?=Sin hielo, por favor.=Bez lodu proszę.
la cuenta=rachunek=¿Algo más?=Coś jeszcze?=No, la cuenta, por favor.=Nie, rachunek proszę.
pagar=płacić=¿Paga con tarjeta?=Płaci pan kartą?=¿Puedo pagar en efectivo?=Czy mogę zapłacić gotówką?""",
            "me han cobrado de más=policzono mi za dużo;cuentas separadas=osobne rachunki;yo no he pedido esto=nie zamawiałem tego;¿qué me recomienda?=co pan poleca?", "Wyjaśnij pomyłkę w zamówieniu i uzgodnij osobne rachunki."),
        plan("restaurant", "kelner", """la mesa=stolik=¿Cuántas personas son?=Ile osób?=Una mesa para dos.=Stolik dla dwóch osób.
el menú=menu=¿Qué necesita?=Czego pan potrzebuje?=El menú, por favor.=Menu proszę.
sin carne=bez mięsa=¿Come carne?=Je pan mięso?=No, lo quiero sin carne.=Nie, chcę to bez mięsa.
el plato=danie=¿Le gusta el plato?=Smakuje panu danie?=Sí, el plato está rico.=Tak, danie jest smaczne.
la cuenta=rachunek=¿Quiere postre?=Chce pan deser?=No, la cuenta, por favor.=Nie, rachunek proszę.
la propina=napiwek=¿Está todo bien?=Wszystko w porządku?=Sí, la propina es para usted.=Tak, napiwek jest dla pana.""",
            "soy alérgico a=mam alergię na;la comida está fría=jedzenie jest zimne;la hoja de reclamaciones=księga skarg;¿lleva frutos secos?=czy zawiera orzechy?", "Zapytaj o alergeny, wyjaśnij pomyłkę i zgłoś reklamację posiłku."),
        plan("cafe", "barista", """un café=kawa=¿Qué le pongo?=Co podać?=Un café, por favor.=Kawę proszę.
con leche=z mlekiem=¿Solo o con leche?=Czarna czy z mlekiem?=Con leche, por favor.=Z mlekiem proszę.
sin azúcar=bez cukru=¿Con azúcar?=Z cukrem?=No, sin azúcar.=Nie, bez cukru.
para llevar=na wynos=¿Para tomar aquí?=Na miejscu?=No, para llevar.=Nie, na wynos.
el precio=cena=¿Quiere un cruasán?=Chce pan croissanta?=¿Cuál es el precio?=Jaka jest cena?
la cuenta=rachunek=¿Algo más?=Coś jeszcze?=No, la cuenta, por favor.=Nie, rachunek proszę.""",
            "se ha equivocado=pomylił się pan;leche sin lactosa=mleko bez laktozy;falta una cosa=brakuje jednej rzeczy;quédese con el cambio=reszty nie trzeba", "Doprecyzuj zamówienie i wyjaśnij niezgodność z paragonem."),
        plan("shopping", "sprzedawca w sklepie z ubraniami", """el color=kolor=¿Qué color busca?=Jakiego koloru pan szuka?=Busco el color negro.=Szukam czarnego.
la talla=rozmiar=¿Qué talla tiene?=Jaki ma pan rozmiar?=Tengo la talla M.=Mam rozmiar M.
probar=przymierzać=¿Le gusta?=Podoba się panu?=Sí, ¿me lo puedo probar?=Tak, mogę to przymierzyć?
el precio=cena=¿Le queda bien?=Dobrze leży?=Sí. ¿Cuál es el precio?=Tak. Jaka jest cena?
la tarjeta=karta=¿Cómo quiere pagar?=Jak chce pan zapłacić?=Con tarjeta, por favor.=Kartą proszę.
el recibo=paragon=¿Necesita algo más?=Potrzebuje pan czegoś jeszcze?=El recibo, por favor.=Paragon proszę.""",
            "quiero devolverlo=chcę to zwrócić;tiene un defecto=ma wadę;cambiarlo por otro=wymienić na inny;el plazo de devolución=termin zwrotu", "Zwróć towar i wyjaśnij warunki wymiany."),
        plan("airport", "pracownik lotniska", """el billete=bilet=¿Tiene el billete?=Ma pan bilet?=Sí, aquí está mi billete.=Tak, oto mój bilet.
el pasaporte=paszport=¿Y el pasaporte?=A paszport?=Aquí está mi pasaporte.=Oto mój paszport.
el equipaje=bagaż=¿Lleva equipaje?=Ma pan bagaż?=Sí, este es mi equipaje.=Tak, to mój bagaż.
el vuelo=lot=¿Adónde va?=Dokąd pan leci?=Mi vuelo es a Varsovia.=Mój lot jest do Warszawy.
la puerta=bramka=¿Tiene alguna pregunta?=Ma pan jakieś pytanie?=¿Dónde está la puerta?=Gdzie jest bramka?
el retraso=opóźnienie=¿Ha visto la pantalla?=Widział pan tablicę odlotów?=¿Hay retraso?=Czy jest opóźnienie?""",
            "perder la conexión=stracić przesiadkę;mi maleta no ha llegado=moja walizka nie dotarła;poner una reclamación=złożyć reklamację;el siguiente vuelo=następny lot", "Wyjaśnij opóźnienie i problem z bagażem lub przesiadką."),
        plan("taxi", "taksówkarz", """el destino=cel podróży=¿Cuál es su destino?=Dokąd pan jedzie?=Mi destino es el hotel.=Jadę do hotelu.
la dirección=adres=¿Tiene la dirección?=Ma pan adres?=Sí, esta es la dirección.=Tak, to jest adres.
el centro=centrum=¿Está en el centro?=To jest w centrum?=Sí, está en el centro.=Tak, jest w centrum.
el precio=cena=¿Vamos ya?=Jedziemy?=¿Cuál es el precio?=Jaka jest cena?
aquí=tutaj=¿Dónde paro?=Gdzie się zatrzymać?=Pare aquí, por favor.=Proszę się tu zatrzymać.
el recibo=paragon=¿Necesita algo más?=Potrzebuje pan czegoś jeszcze?=Sí, el recibo, por favor.=Tak, paragon proszę.""",
            "hay un atasco=jest korek;ir por otro camino=jechać inną drogą;un precio cerrado=stała cena;tengo prisa=spieszy mi się", "Wyjaśnij trasę i ustal cenę z uwzględnieniem objazdu."),
        plan("people", "nowo poznana osoba na imprezie w Alicante", """el nombre=imię=¿Cuál es tu nombre?=Jak masz na imię?=Mi nombre es Adam.=Mam na imię Adam (wstaw swoje).
vivir=mieszkać=¿Dónde vives?=Gdzie mieszkasz?=Vivo en Alicante.=Mieszkam w Alicante.
hablar=mówić=¿Hablas español?=Mówisz po hiszpańsku?=Hablo un poco de español.=Mówię trochę po hiszpańsku.
el trabajo=praca=¿Te gusta tu trabajo?=Lubisz swoją pracę?=Sí, me gusta mi trabajo.=Tak, lubię swoją pracę.
los amigos=znajomi=¿Tienes amigos aquí?=Masz tu znajomych?=Sí, tengo amigos aquí.=Tak, mam tu znajomych.
conocer=poznawać=¿Qué quieres hacer?=Co chcesz robić?=Quiero conocer gente.=Chcę poznawać ludzi.""",
            "llevo dos años aquí=jestem tu od dwóch lat;me dedico a=zajmuję się;echar de menos=tęsknić;en mi tiempo libre=w wolnym czasie", "Podtrzymaj rozmowę o doświadczeniach, planach i wspólnych zainteresowaniach."),
        plan("date", "osoba, z którą uczeń jest na randce", """la cita=randka=¿Es tu primera cita?=To twoja pierwsza randka?=Sí, es mi primera cita.=Tak, to moja pierwsza randka.
los intereses=zainteresowania=¿Qué intereses tienes?=Jakie masz zainteresowania?=Tengo muchos intereses.=Mam wiele zainteresowań.
el cine=kino=¿Te gusta el cine?=Lubisz kino?=Sí, me gusta el cine.=Tak, lubię kino.
el paseo=spacer=¿Damos un paseo?=Idziemy na spacer?=Sí, damos un paseo.=Tak, idziemy na spacer.
quedar=umówić się=¿Quieres quedar otro día?=Chcesz się umówić innego dnia?=Sí, quiero quedar contigo.=Tak, chcę się z tobą umówić.
el sábado=sobota=¿Qué día puedes?=Którego dnia możesz?=Puedo el sábado.=Mogę w sobotę.""",
            "me lo paso bien contigo=dobrze się z tobą bawię;¿te apetece un café?=masz ochotę na kawę?;tener en común=mieć wspólnego;prefiero otro día=wolę inny dzień", "Zaproponuj spotkanie, wyraź preferencje i uprzejmie przyjmij odmowę."),
        plan("rent", "pośrednik wynajmu mieszkań", """el piso=mieszkanie=¿Qué busca?=Czego pan szuka?=Busco un piso.=Szukam mieszkania.
el alquiler=czynsz=¿Qué quiere saber?=Co chce pan wiedzieć?=¿Cuánto es el alquiler?=Ile wynosi czynsz?
los gastos=opłaty=¿Algo más sobre el precio?=Coś jeszcze o cenie?=¿Los gastos están incluidos?=Czy opłaty są wliczone?
la fianza=kaucja=¿Tiene otra pregunta?=Ma pan inne pytanie?=¿Cuánto es la fianza?=Ile wynosi kaucja?
el contrato=umowa=¿Le gusta el piso?=Podoba się panu mieszkanie?=Sí, quiero ver el contrato.=Tak, chcę zobaczyć umowę.
el propietario=właściciel=¿Con quién quiere hablar?=Z kim chce pan rozmawiać?=Con el propietario, por favor.=Z właścicielem proszę.""",
            "firmar el contrato=podpisać umowę;la duración mínima=minimalny okres;devolver la fianza=zwrócić kaucję;¿se admiten mascotas?=czy można mieć zwierzęta?", "Omów warunki najmu i uzgodnij termin oglądania mieszkania."),
        plan("interview", "rekruter", """el puesto=stanowisko=¿Por qué está aquí?=Dlaczego pan tu jest?=Me interesa el puesto.=Interesuje mnie to stanowisko.
la experiencia=doświadczenie=¿Tiene experiencia?=Ma pan doświadczenie?=Sí, tengo experiencia.=Tak, mam doświadczenie.
las habilidades=umiejętności=¿Qué sabe hacer?=Co pan umie?=Tengo buenas habilidades técnicas.=Mam dobre umiejętności techniczne.
el equipo=zespół=¿Trabaja bien con otros?=Dobrze pracuje pan z innymi?=Sí, trabajo bien en equipo.=Tak, dobrze pracuję w zespole.
el horario=grafik=¿Tiene alguna pregunta?=Ma pan jakieś pytanie?=¿Cuál es el horario?=Jaki jest grafik?
el sueldo=wynagrodzenie=¿Algo más?=Coś jeszcze?=¿Cuál es el sueldo?=Jakie jest wynagrodzenie?""",
            "mis puntos fuertes=moje mocne strony;resolver un problema=rozwiązać problem;trabajar bajo presión=pracować pod presją;aportar algo al equipo=wnieść coś do zespołu", "Opisz projekt, mocne strony i rozwiązanie problemu w pracy."),
        plan("employer", "pracodawca, który odebrał telefon", """la oferta=oferta=Hola, ¿dígame?=Halo, słucham?=Llamo por la oferta de trabajo.=Dzwonię w sprawie oferty pracy.
el puesto=stanowisko=¿Qué puesto le interesa?=Jakie stanowisko pana interesuje?=El puesto de camarero.=Stanowisko kelnera.
la disponibilidad=dyspozycyjność=¿Cuándo puede empezar?=Kiedy może pan zacząć?=Tengo disponibilidad inmediata.=Jestem dostępny od zaraz.
el horario=grafik=¿Tiene alguna pregunta?=Ma pan jakieś pytanie?=¿Cuál es el horario?=Jaki jest grafik?
la entrevista=rozmowa kwalifikacyjna=¿Quiere venir a hablar?=Chce pan przyjść porozmawiać?=Sí, ¿cuándo es la entrevista?=Tak, kiedy jest rozmowa?
el contacto=kontakt=¿Me da su contacto?=Da mi pan swój kontakt?=Sí, este es mi contacto.=Tak, to mój kontakt.""",
            "le llamo por el anuncio=dzwonię w sprawie ogłoszenia;¿qué requisitos piden?=jakie są wymagania?;confirmar la cita=potwierdzić spotkanie;enviar el currículum=wysłać CV", "Dopytaj o wymagania i potwierdź ustalenia telefonicznie."),
        plan("hotelwork", "gość hotelu, a uczeń pracuje w recepcji", """la reserva=rezerwacja=Buenos días, ¿puede ayudarme?=Dzień dobry, może mi pan pomóc?=Sí. ¿Tiene una reserva?=Tak. Ma pan rezerwację?
la habitación=pokój=¿Está lista mi habitación?=Czy mój pokój jest gotowy?=Sí, su habitación está lista.=Tak, pana pokój jest gotowy.
la llave=klucz=¿Dónde está mi llave?=Gdzie jest mój klucz?=Aquí tiene la llave.=Oto klucz.
el servicio=obsługa=¿El servicio está incluido?=Czy obsługa jest wliczona?=Sí, el servicio está incluido.=Tak, obsługa jest wliczona.
la queja=skarga=¿Puedo hablar con usted?=Mogę z panem porozmawiać?=Claro, ¿tiene alguna queja?=Oczywiście, ma pan jakąś skargę?
el huésped=gość=¿Quién es ese hombre?=Kim jest ten mężczyzna?=Es un huésped del hotel.=To gość hotelu.""",
            "lamento las molestias=przepraszam za kłopot;ahora mismo lo soluciono=zaraz to załatwię;le ofrezco otra habitación=proponuję panu inny pokój;¿en qué puedo ayudarle?=w czym mogę pomóc?", "Przyjmij reklamację gościa i zaproponuj profesjonalne rozwiązanie."),
        plan("maintenance", "kierownik hotelu, a uczeń jest konserwatorem", """la avería=usterka=¿Qué pasa?=Co się dzieje?=Hay una avería.=Jest usterka.
la luz=światło=¿Qué no funciona?=Co nie działa?=No funciona la luz.=Nie działa światło.
reparar=naprawiać=¿Puede repararlo?=Może pan to naprawić?=Sí, puedo repararlo.=Tak, mogę to naprawić.
la herramienta=narzędzie=¿Qué necesita?=Czego pan potrzebuje?=Necesito una herramienta.=Potrzebuję narzędzia.
la seguridad=bezpieczeństwo=¿Por qué corta la luz?=Dlaczego odcina pan prąd?=Por seguridad.=Dla bezpieczeństwa.
el mantenimiento=konserwacja=¿Dónde trabaja?=Gdzie pan pracuje?=Trabajo en mantenimiento.=Pracuję w dziale technicznym.""",
            "cortar la corriente=odciąć prąd;hay una fuga de agua=jest wyciek wody;cambiar la pieza=wymienić część;llevar guantes=nosić rękawice", "Opisz diagnozę, działania naprawcze i środki bezpieczeństwa."),
        plan("electronics", "kolega inżynier przy stole warsztatowym", """el circuito=obwód=¿Qué es esto?=Co to jest?=Es un circuito.=To jest obwód.
la corriente=prąd=¿Hay corriente?=Jest prąd?=No, no hay corriente.=Nie, nie ma prądu.
medir=mierzyć=¿Qué vas a hacer?=Co zrobisz?=Voy a medir la tensión.=Zmierzę napięcie.
la tensión=napięcie=¿Cómo es la tensión?=Jakie jest napięcie?=La tensión es baja.=Napięcie jest niskie.
la resistencia=rezystancja=¿Y la resistencia?=A rezystancja?=La resistencia es alta.=Rezystancja jest wysoka.
el sensor=czujnik=¿Dónde está el fallo?=Gdzie jest usterka?=El sensor no funciona.=Czujnik nie działa.""",
            "un cortocircuito=zwarcie;la placa se calienta=płytka się grzeje;descartar una causa=wykluczyć przyczynę;según las mediciones=według pomiarów", "Uzasadnij hipotezę usterki i opisz pomiary oraz wynik testu."),
        plan("emergency", "dyspozytor numeru 112 w symulacji", """la ayuda=pomoc=¿Qué necesita?=Czego pan potrzebuje?=¡Necesito ayuda!=Potrzebuję pomocy!
el peligro=niebezpieczeństwo=¿Hay peligro?=Czy jest niebezpiecznie?=Sí, hay peligro.=Tak, jest niebezpiecznie.
la ubicación=lokalizacja=¿Cuál es su ubicación?=Jaka jest pana lokalizacja?=Esta es mi ubicación.=To moja lokalizacja.
la dirección=adres=¿Tiene la dirección?=Zna pan adres?=Sí, esta es la dirección.=Tak, to jest adres.
la ambulancia=karetka=¿Hay heridos?=Czy są ranni?=Sí, necesito una ambulancia.=Tak, potrzebuję karetki.
la policía=policja=¿Llamo a alguien más?=Wezwać kogoś jeszcze?=Sí, llame a la policía.=Tak, proszę wezwać policję.""",
            "ha habido un accidente=był wypadek;está inconsciente=jest nieprzytomny;no respira bien=źle oddycha;estamos cerca de=jesteśmy blisko", "W symulacji przekaż dyspozytorowi lokalizację i opis zdarzenia."),
        plan("daily", "znajomy przy kawie", """el día=dzień=¿Qué tal el día?=Jak minął dzień?=Muy bien, un día tranquilo.=Bardzo dobrze, spokojny dzień.
hoy=dzisiaj=¿Qué haces hoy?=Co dziś robisz?=Hoy descanso.=Dziś odpoczywam.
el trabajo=praca=¿Cómo va el trabajo?=Jak idzie praca?=El trabajo va bien.=Praca idzie dobrze.
la casa=dom=¿Dónde estás ahora?=Gdzie teraz jesteś?=Estoy en casa.=Jestem w domu.
el tiempo=pogoda=¿Qué tiempo hace?=Jaka jest pogoda?=Hace buen tiempo.=Jest ładna pogoda.
mañana=jutro=¿Qué haces mañana?=Co robisz jutro?=Mañana trabajo.=Jutro pracuję.""",
            "he quedado con un amigo=umówiłem się z kolegą;suelo levantarme temprano=zwykle wstaję wcześnie;tengo pensado=mam w planach;acabo de llegar=właśnie przyszedłem", "Opowiedz o dniu, planach i doświadczeniach."),
        plan("free", "znajomy, który gada o wszystkim", """hablar=mówić=¿Por qué aprendes español?=Dlaczego uczysz się hiszpańskiego?=Quiero hablar con la gente.=Chcę rozmawiać z ludźmi.
el tema=temat=¿De qué hablamos?=O czym gadamy?=Elige tú el tema.=Ty wybierz temat.
la idea=pomysł=¿Vamos a la playa?=Idziemy na plażę?=Sí, es una buena idea.=Tak, to dobry pomysł.
la opinión=opinia=¿Te gusta España?=Podoba ci się Hiszpania?=En mi opinión, sí.=Moim zdaniem tak.
la pregunta=pytanie=¿Todo claro?=Wszystko jasne?=No, tengo una pregunta.=Nie, mam pytanie.
el ejemplo=przykład=¿Me das un ejemplo?=Dasz mi przykład?=Sí, este es un ejemplo.=Tak, to jest przykład.""",
            "desde mi punto de vista=z mojego punktu widzenia;no estoy de acuerdo=nie zgadzam się;por un lado=z jednej strony;depende de=to zależy od", "Rozwijaj temat ucznia, argumentację i naturalny dialog.")
    )

    fun basic(level: Level): Boolean = level == Level.A1 || level == Level.A2
    fun steps(id: String): List<Step> = steps[id] ?: steps.getValue("daily")
    fun role(id: String): String = roles[id] ?: roles.getValue("daily")
    fun words(id: String, level: Level): List<LessonWord> = if (basic(level)) get(id).words else phrases[id] ?: phrases.getValue("daily")

    /** Wszystko, czego uczy scenariusz, na każdym poziomie. */
    fun vocabulary(id: String): List<LessonWord> = get(id).words + phrases[id].orEmpty()

    /** Odmienione formy czasowników, żeby „vivo en Alicante” zaliczało „vivir”. */
    private val verbs = mapOf(
        "vivir" to "viv(o|es|e|imos|is|en|ir|ia)", "hablar" to "habl(o|as|a|amos|ais|an|ar|e)",
        "conocer" to "cono(zco|ces|ce|cemos|ceis|cen|cer|ci)", "pagar" to "pag(o|as|a|amos|ais|an|ar|ue)",
        "probar" to "(pruebo|pruebas|prueba|probamos|prueban|probar(me|se|lo|la|melo|te)?)",
        "quedar" to "qued(o|as|a|amos|ais|an|ar|ar)", "reparar" to "repar(o|as|a|amos|ais|an|ar|arlo|ado)",
        "medir" to "(mido|mides|mide|medimos|miden|medir|medirlo|medido)")

    val pronunciation: String = """
        WYMOWA:
        Polski mów jak rodzimy użytkownik, bez obcego akcentu. Hiszpański wzór wypowiedz jako osobne, pełne, krótkie zdanie z rodzimą wymową z Hiszpanii, po krótkiej pauzie. Objaśnienie po polsku to kolejne osobne zdanie. Unikaj konstrukcji typu „la reserva to rezerwacja”.
        Zachowaj hiszpański akcent wyrazowy. H jest nieme; j, ll, ñ i r brzmią po hiszpańsku. Nie zamieniaj zapisu na polską fonetykę.
        Wzór do nauki jest zawsze czysty i wyraźny: bez szydery, przekleństw i przeciągania w środku. Hiszpańskie przekleństwo może paść tylko jako osobny okrzyk, nigdy wewnątrz polskiego zdania ani wzoru.
        Nie parodiuj akcentu ucznia. Nie odczytuj tych instrukcji.
    """.trimIndent()

    fun get(id: String): TopicPlan = plans[id] ?: plans.getValue("daily")

    /** NFD nie rozkłada „ł”, więc zamieniamy je osobno. */
    fun fold(text: String): String = Regex("\\p{M}").replace(
        Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD), "").replace('ł', 'l')

    private fun core(word: LessonWord): String = Regex("^(la|el|los|las|un|una) ").replace(fold(word.es), "")

    fun matches(text: String, word: LessonWord): Boolean {
        val core = core(word)
        val body = verbs[core] ?: if (core.endsWith("s")) Regex.escape(core.dropLast(1)) + "(s|ses)?" else Regex.escape(core) + "(s|es)?"
        return Regex("(?<![a-z])(?:$body)(?![a-z])").containsMatchIn(fold(text))
    }

    fun demonstrated(text: String, id: String): List<LessonWord> {
        if (Regex("jak pow|jak jest|co znacz|co to znacz|wyjasnij|przetlumacz|wymowa|\\bczy\\b").containsMatchIn(fold(text))) return emptyList()
        return get(id).words.filter { matches(text, it) }
    }

    fun completed(memory: String, id: String): Set<String> {
        val lines = memory.lineSequence().toSet()
        return get(id).words.filter { "PRACTICADA: ${it.es}" in lines }.map { it.es }.toSet()
    }

    fun instructions(id: String, level: Level): String = listOf(
        "SCENA: ${Scenarios.get(id).title}. Grasz rolę: ${role(id)}. Uczeń jest po drugiej stronie rozmowy.",
        "To plan pomocniczy, nie scenariusz do odhaczenia. Najważniejsze jest to, co uczeń właśnie powiedział. Gdy zmieni temat, idź za nim i dobierz słowa do nowego tematu.",
        "Słowa pasujące do sceny: ${words(id, level).joinToString("; ") { "${it.es}: ${it.pl}" }}. Używaj ich tylko wtedy, gdy pasują do rozmowy.",
        if (basic(level)) "" else "Zadanie na poziomie $level: ${get(id).advanced} Nie cofaj ucznia do pojedynczych słów."
    ).filter { it.isNotBlank() }.joinToString("\n")
}
