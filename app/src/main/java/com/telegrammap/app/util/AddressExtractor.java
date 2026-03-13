package com.telegrammap.app.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 텔레그램 메시지 텍스트에서 한국 주소를 추출하는 유틸리티.
 * 
 * 지원 패턴:
 *  - "서울특별시 강남구 테헤란로 123"
 *  - "경기도 성남시 분당구 판교로 456"
 *  - "부산 해운대구 센텀2로 11"
 *  - 도로명 주소, 지번 주소 모두 인식
 */
public class AddressExtractor {

    // 광역시/도 목록
    private static final String CITY_PATTERN =
            "(?:서울특별시|서울시|서울|부산광역시|부산|대구광역시|대구|인천광역시|인천|" +
            "광주광역시|광주|대전광역시|대전|울산광역시|울산|세종특별자치시|세종|" +
            "경기도|경기|강원특별자치도|강원도|강원|충청북도|충북|충청남도|충남|" +
            "전라북도|전북|전라남도|전남|경상북도|경북|경상남도|경남|" +
            "제주특별자치도|제주도|제주)";

    // 도로명 주소 패턴
    private static final Pattern ROAD_PATTERN = Pattern.compile(
            CITY_PATTERN +
            "\\s*[가-힣]+(?:시|군|구)?" +
            "(?:\\s*[가-힣]+(?:시|군|구))?" +
            "\\s*[가-힣0-9]+(?:로|길|대로|길)" +
            "\\s*[0-9]+(?:-[0-9]+)?(?:\\s*[0-9]+동)?",
            Pattern.UNICODE_CHARACTER_CLASS
    );

    // 지번 주소 패턴
    private static final Pattern JIBUN_PATTERN = Pattern.compile(
            CITY_PATTERN +
            "\\s*[가-힣]+(?:시|군|구)" +
            "(?:\\s*[가-힣]+(?:읍|면|동|리|가))?" +
            "\\s*[0-9]+(?:-[0-9]+)?",
            Pattern.UNICODE_CHARACTER_CLASS
    );

    // 짧은 장소명 패턴 (구/동 단위)
    private static final Pattern SHORT_PATTERN = Pattern.compile(
            "[가-힣]+(?:특별시|광역시|시|군)\\s+[가-힣]+(?:구|군)\\s+[가-힣0-9]+(?:동|면|읍|리|가)?",
            Pattern.UNICODE_CHARACTER_CLASS
    );

    public static List<String> extractAddresses(String text) {
        List<String> results = new ArrayList<>();
        if (text == null || text.isEmpty()) return results;

        // 1차: 도로명 주소
        addMatches(ROAD_PATTERN.matcher(text), results);

        // 2차: 지번 주소 (도로명 못 찾으면)
        if (results.isEmpty()) {
            addMatches(JIBUN_PATTERN.matcher(text), results);
        }

        // 3차: 짧은 형태 (구/동)
        if (results.isEmpty()) {
            addMatches(SHORT_PATTERN.matcher(text), results);
        }

        return results;
    }

    /**
     * 주소가 가장 많이 포함될 것 같은 핵심 주소 1개 반환.
     */
    public static String extractBestAddress(String text) {
        List<String> addresses = extractAddresses(text);
        if (addresses.isEmpty()) return null;

        // 가장 긴 것을 반환 (더 구체적인 주소)
        String best = addresses.get(0);
        for (String addr : addresses) {
            if (addr.length() > best.length()) best = addr;
        }
        return best.trim();
    }

    private static void addMatches(Matcher matcher, List<String> results) {
        while (matcher.find()) {
            String match = matcher.group().trim();
            if (!match.isEmpty() && !results.contains(match)) {
                results.add(match);
            }
        }
    }
}
