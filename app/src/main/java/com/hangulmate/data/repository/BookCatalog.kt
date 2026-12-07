package com.hangulmate.data.repository

import com.hangulmate.domain.model.BookChapterMeta

/**
 * The 60 EPS-TOPIK textbook chapters (Book 1: 1–30, Book 2: 31–60).
 *
 * Korean and English titles are the textbook's own unit titles (same
 * source as the grammar seed's unit_title / unit_title_en); Nepali
 * titles are their translations. This catalog only drives the chapter
 * list — whether a chapter can be opened depends on its content file
 * being bundled (see BookRepository), never on this list.
 */
object BookCatalog {

    val chapters: List<BookChapterMeta> = listOf(
        // Book 1 (chapters 1–30)
        BookChapterMeta(1, "자기소개", "आत्म-परिचय", "Self Introduction"),
        BookChapterMeta(2, "생활용품", "दैनिक आवश्यक सामान", "Daily Necessities"),
        BookChapterMeta(3, "위치와 장소", "स्थान र ठाउँ", "Locations and Places"),
        BookChapterMeta(4, "동작과 사물", "क्रिया र वस्तु", "Actions and Objects"),
        BookChapterMeta(5, "날짜와 요일", "मिति र बार", "Dates and Days of the Week"),
        BookChapterMeta(6, "하루 일과", "दैनिक दिनचर्या", "Daily Routine"),
        BookChapterMeta(7, "계절과 날씨", "ऋतु र मौसम", "Seasons and the Weather"),
        BookChapterMeta(8, "가족과 친구", "परिवार र साथी", "Family and Friends"),
        BookChapterMeta(9, "음식 주문", "खाना अर्डर", "Ordering Food"),
        BookChapterMeta(10, "물건 구입", "सामान किन्ने", "Shopping"),
        BookChapterMeta(11, "집안일", "घरको काम", "Household Chores"),
        BookChapterMeta(12, "대중교통", "सार्वजनिक यातायात", "Public Transportation"),
        BookChapterMeta(13, "주말 활동", "सप्ताहन्तका गतिविधि", "Weekend Activities"),
        BookChapterMeta(14, "길 찾기", "बाटो खोज्ने", "Getting Directions"),
        BookChapterMeta(15, "옷차림", "पहिरन", "Clothing"),
        BookChapterMeta(16, "집 구하기", "घर खोज्ने", "Finding a House"),
        BookChapterMeta(17, "휴가", "बिदा", "Vacation"),
        BookChapterMeta(18, "취미", "शौक", "Hobbies"),
        BookChapterMeta(19, "요리", "खाना पकाउने", "Cooking"),
        BookChapterMeta(20, "인터넷과 스마트폰", "इन्टरनेट र स्मार्टफोन", "The Internet and Smartphones"),
        BookChapterMeta(21, "병원", "अस्पताल", "Hospital"),
        BookChapterMeta(22, "약국", "औषधि पसल", "Pharmacy"),
        BookChapterMeta(23, "우체국", "हुलाक कार्यालय", "Post Office"),
        BookChapterMeta(24, "은행", "बैंक", "Bank"),
        BookChapterMeta(25, "외국인 근로자 지원 기관", "विदेशी कामदार सहायता संस्था", "Foreign Workers Support Center"),
        BookChapterMeta(26, "한국의 주거 문화와 음식 문화", "कोरियाको आवास संस्कृति र खाना संस्कृति", "Korean Housing Culture and Food Culture"),
        BookChapterMeta(27, "한국의 기념일", "कोरियाका स्मरणीय दिन", "Korean Commemorative Days"),
        BookChapterMeta(28, "한국의 명절", "कोरियाका परम्परागत चाडपर्व", "Korean Traditional Holidays"),
        BookChapterMeta(29, "한국의 예절", "कोरियाली शिष्टाचार", "Korean Etiquette"),
        BookChapterMeta(30, "한국의 대중문화", "कोरियाली लोकप्रिय संस्कृति", "Korean Popular Culture"),
        // Book 2 (chapters 31–60)
        BookChapterMeta(31, "복장과 근무 태도", "कामको पहिरन र व्यवहार", "Work Attire and Attitude"),
        BookChapterMeta(32, "회사 시설 이용", "कम्पनीका सुविधा प्रयोग", "Using Company Facilities"),
        BookChapterMeta(33, "동료와의 관계", "सहकर्मीसँगको सम्बन्ध", "Relationships with Colleagues"),
        BookChapterMeta(34, "성희롱 및 성추행 예방", "यौन दुर्व्यवहार रोकथाम", "Preventing Sexual Harassment"),
        BookChapterMeta(35, "작업장 관리", "कार्यस्थल व्यवस्थापन", "Workplace Management"),
        BookChapterMeta(36, "출하 관리", "ढुवानी व्यवस्थापन", "Shipping Management"),
        BookChapterMeta(37, "기계 가공", "मेसिन प्रशोधन", "Machine Processing"),
        BookChapterMeta(38, "기계 조립", "मेसिन जडान", "Machine Assembly"),
        BookChapterMeta(39, "금속 가공", "धातु प्रशोधन", "Metal Processing"),
        BookChapterMeta(40, "플라스틱 고무 성형", "प्लास्टिक तथा रबर मोल्डिङ", "Plastic and Rubber Molding"),
        BookChapterMeta(41, "섬유 제조", "कपडा उत्पादन", "Textile Manufacturing"),
        BookChapterMeta(42, "가구 제작", "फर्निचर बनाउने", "Furniture Making"),
        BookChapterMeta(43, "건축 시공", "भवन निर्माण", "Construction Work"),
        BookChapterMeta(44, "토목 시공", "सिभिल निर्माण", "Civil Engineering Work"),
        BookChapterMeta(45, "농작물 재배", "बाली खेती", "Growing Crops"),
        BookChapterMeta(46, "사육 관리", "पशुपालन व्यवस्थापन", "Livestock Management"),
        BookChapterMeta(47, "연안 어업과 양식", "तटीय माछा व्यवसाय र माछापालन", "Coastal Fishing and Aquaculture"),
        BookChapterMeta(48, "선체 건조", "जहाज निर्माण", "Shipbuilding"),
        BookChapterMeta(49, "광물 자원 개발 생산", "खनिज स्रोत विकास तथा उत्पादन", "Mineral Resource Development"),
        BookChapterMeta(50, "산림 자원 조성", "वन स्रोत विकास", "Forest Resource Development"),
        BookChapterMeta(51, "숙박 서비스", "आवास सेवा", "Accommodation Services"),
        BookChapterMeta(52, "음식 조리", "खाना तयारी", "Food Preparation"),
        BookChapterMeta(53, "산업 안전 및 보건 표지", "औद्योगिक सुरक्षा तथा स्वास्थ्य चिन्ह", "Industrial Safety and Health Signs"),
        BookChapterMeta(54, "산업 안전 및 보건 수칙", "औद्योगिक सुरक्षा तथा स्वास्थ्य नियम", "Industrial Safety and Health Rules"),
        BookChapterMeta(55, "산업 안전 및 위생 장비", "औद्योगिक सुरक्षा तथा सरसफाइ उपकरण", "Industrial Safety and Hygiene Equipment"),
        BookChapterMeta(56, "산업 재해 및 응급 처치", "औद्योगिक दुर्घटना तथा प्राथमिक उपचार", "Industrial Accidents and First Aid"),
        BookChapterMeta(57, "고용허가제", "रोजगार अनुमति प्रणाली", "Employment Permit System"),
        BookChapterMeta(58, "근로기준법", "श्रम मापदण्ड ऐन", "Labor Standards Act"),
        BookChapterMeta(59, "출입국 관리법", "अध्यागमन व्यवस्थापन ऐन", "Immigration Control Act"),
        BookChapterMeta(60, "근로자 보험", "कामदार बीमा", "Worker Insurance"),
    )

    fun meta(number: Int): BookChapterMeta? = chapters.find { it.number == number }
}
