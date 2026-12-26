package local.clidictionary

/** JMdict's short codes in plain words. No Android in this file. */
object Tags {
    private fun read(s: String) = s.trim().lines().associate { it.trim().substringBefore(' ') to it.trim().substringAfter(' ') }
    private val names = read("""
        n noun
        vs takes する
        vs-s verb (す)
        vs-i verb (する)
        vs-c verb (す, old)
        vz verb (ずる)
        vk verb (くる)
        v1 verb (る)
        v1-s verb (る)
        v5aru verb (う, ある kind)
        v5k-s verb (う, いく kind)
        v5r-i verb (う, irregular)
        v5u-s verb (う, irregular)
        vn verb (ぬ, old)
        vr verb (り, old)
        v-unspec verb
        vt transitive
        vi intransitive
        exp expression
        adj-no takes の
        adj-na adjective (な)
        adj-i adjective (い)
        adj-ix adjective (いい)
        adj-f before a noun
        adj-t adjective (たる)
        adj-pn before a noun
        adj-nari adjective (なり, old)
        adj-ku adjective (く, old)
        adj-shiku adjective (しく, old)
        aux-adj helper adjective
        aux-v helper verb
        aux helper
        adv adverb
        adv-to adverb with と
        n-suf ending of a noun
        n-pref start of a noun
        suf ending
        pref start
        int exclamation
        pn pronoun
        prt particle
        conj joining word
        ctr counter
        num number
        cop is
        unc not sorted
        uk usually in kana
        abbr short for something
        arch very old
        obs old, not used now
        dated old-fashioned
        hist history
        rare rare
        col spoken
        sl slang
        net-sl internet slang
        m-sl manga slang
        vulg rude
        derog insulting
        sens can offend
        X explicit
        hum humble
        hon respectful
        pol polite
        fam familiar
        fem used by women
        male used by men
        chn children's word
        form formal
        poet poetic
        joc joking
        euph softer word
        id idiom
        proverb proverb
        yoji four-kanji word
        on-mim sound word
        quote quotation
        organization organisation
        tradem trademark
        ev event
        place place
        person person
        surname surname
        given given name
        char character
        creat creature
        dei god
        fict fiction
        myth myth
        obj object
        relig religion
        serv service
        doc document
        unclass name
        comp computing
        internet internet
        med medicine
        math maths
        chem chemistry
        anat anatomy
        astron astronomy
        baseb baseball
        ling linguistics
        biol biology
        gramm grammar
        finc finance
        geol geology
        geom geometry
        geogr geography
        bot botany
        mahj mahjong
        mil military
        go go
        vidg video games
        min minerals
        MA martial arts
        phil philosophy
        Buddh Buddhism
        Christn Christianity
        print printing
        bus business
        cards card games
        archit architecture
        psy psychiatry
        psych psychology
        psyanal psychoanalysis
        econ economics
        photo photography
        pharm pharmacology
        physiol physiology
        hanaf flower cards
        zool zoology
        biochem biochemistry
        elec electricity
        electr electronics
        telec telecoms
        genet genetics
        cloth clothing
        aviat aviation
        grmyth Greek myth
        rommyth Roman myth
        jpmyth Japanese myth
        chmyth Chinese myth
        met metalwork
        engr engineering
        civeng civil engineering
        mech mechanical engineering
        horse horse racing
        stockm stock market
        rail railway
        ski skiing
        dent dentistry
        agric farming
        archeol archaeology
        stat statistics
        prowres pro wrestling
        politics politics
        figskt figure skating
        surg surgery
        ent insects
        ecol ecology
        ornith birds
        vet animal medicine
        embryo embryology
        cryst crystals
        gardn gardening
        motor motorsport
        audvid audio and video
        pathol pathology
        paleo fossils
        bra Brazil
        ksb Kansai
        ktb Kanto
        kyb Kyoto
        kyu Kyushu
        osb Osaka
        rkb Okinawa
        thb Tohoku
        tsb Tosa
        hob Hokkaido
        nab Nagano
        tsug Tsugaru
        ateji kanji for its sound
        gikun read by its meaning
        io unusual kana
        iK wrong kanji
        ik wrong kana
        oK old kanji
        ok old kana
        rK rare kanji
        rk rare kana
    """)
    fun of(code: String) = names[code] ?: if (code.startsWith("v5")) "verb (う)" else if (code.startsWith("v4") || code.startsWith("v2")) "verb (old)" else code
    fun of(codes: List<String>) = codes.map(::of).distinct().joinToString(", ")

    private val languages = read("""
        eng English
        ger German
        fre French
        por Portuguese
        dut Dutch
        ita Italian
        spa Spanish
        rus Russian
        chi Chinese
        kor Korean
        lat Latin
        gre Greek
        grc Greek
        san Sanskrit
        ain Ainu
        ara Arabic
        hin Hindi
        tha Thai
        vie Vietnamese
        ind Indonesian
        may Malay
        swe Swedish
        nor Norwegian
        dan Danish
        fin Finnish
        hun Hungarian
        pol Polish
        cze Czech
        tur Turkish
        per Persian
        heb Hebrew
        tib Tibetan
        mon Mongolian
        haw Hawaiian
    """)
    fun language(code: String) = languages[code] ?: code
}
