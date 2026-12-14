package com.amatuer3.demo.service;

import java.util.List;

/**
 * Subject catalogue derived from Tanzania's 2023 Secondary Education
 * Curriculum (Form I-IV). Codes are stable internal system codes so schools
 * can use them consistently in class assignments and Excel uploads.
 */
public final class CurriculumCatalog {
    private CurriculumCatalog() {}

    public record Entry(String code, String name, boolean core) {}

    public static List<Entry> subjects() {
        return List.of(
                new Entry("MATH", "Mathematics", true),
                new Entry("KIS", "Kiswahili", true),
                new Entry("ENG", "English Language", true),
                new Entry("BUS", "Business Studies", true),
                new Entry("GEO", "Geography", true),
                new Entry("THI", "History of Tanzania and Ethics", true),
                new Entry("PHY", "Physics", false),
                new Entry("CHEM", "Chemistry", false),
                new Entry("BIO", "Biology", false),
                new Entry("AGRI", "Agriculture", false),
                new Entry("CS", "Computer Science", false),
                new Entry("FHN", "Food and Human Nutrition", false),
                new Entry("SPORT", "Sport Studies", false),
                new Entry("TEXT", "Textile and Garment Construction", false),
                new Entry("FINE", "Fine Art", false),
                new Entry("THEATRE", "Theatre Arts", false),
                new Entry("ADDMATH", "Additional Mathematics", false),
                new Entry("LITENG", "Literature in English", false),
                new Entry("FASIKI", "Fasihi ya Kiswahili", false),
                new Entry("FRENCH", "French", false),
                new Entry("ARABIC", "Arabic", false),
                new Entry("CHINESE", "Chinese", false),
                new Entry("MUSIC", "Music", false),
                new Entry("HIST", "History", false),
                new Entry("BOOK", "Book-keeping", false),
                new Entry("BIBLE", "Bible Knowledge", false),
                new Entry("ISLAMIC", "Dini ya Kiislamu", false)
        );
    }
}
