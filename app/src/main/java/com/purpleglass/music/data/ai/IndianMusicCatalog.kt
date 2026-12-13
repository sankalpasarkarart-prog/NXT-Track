package com.purpleglass.music.data.ai

data class LanguageOption(
    val id: String,
    val name: String,
    val nativeLabel: String,
    val searchKeywords: List<String>
)

data class CuratedArtistOption(
    val name: String,
    val languageId: String,
    val subtitle: String,
    val accentHex: Long
)

object IndianMusicCatalog {

    val LANGUAGES = listOf(
        LanguageOption("English", "English", "Global & Indie", listOf("english hit songs", "pop indie hits", "english chill tracks")),
        LanguageOption("Hindi", "Hindi", "हिन्दी", listOf("hindi romantic hits", "bollywood top songs", "latest hindi music")),
        LanguageOption("Bengali", "Bengali", "বাংলা", listOf("bengali modern songs", "kolkata indie bengali music", "rabindra sangeet adhunik")),
        LanguageOption("Assamese", "Assamese", "অসমীয়া", listOf("assamese hit songs", "assamese modern zubeen papon", "assamese bihu melody")),
        LanguageOption("Telugu", "Telugu", "తెలుగు", listOf("telugu melody hit songs", "tollywood latest songs", "telugu superhit music")),
        LanguageOption("Tamil", "Tamil", "தமிழ்", listOf("tamil hit songs", "kollywood latest melody", "tamil chill tracks")),
        LanguageOption("Kannada", "Kannada", "ಕನ್ನಡ", listOf("kannada hit songs", "sandalwood latest melody", "kannada evergreen songs")),
        LanguageOption("Malayalam", "Malayalam", "മലയാളം", listOf("malayalam melody songs", "mollywood hit songs", "malayalam indie music")),
        LanguageOption("Marathi", "Marathi", "मराठी", listOf("marathi hit songs", "marathi romantic melody", "ajay atul marathi songs")),
        LanguageOption("Punjabi", "Punjabi", "ਪੰਜਾਬੀ", listOf("punjabi hit songs", "latest punjabi pop", "punjabi chill tracks")),
        LanguageOption("Gujarati", "Gujarati", "ગુજરાતી", listOf("gujarati hit songs", "gujarati sugam sangeet folk", "latest gujarati tracks")),
        LanguageOption("Odia", "Odia", "ଓଡ଼ିଆ", listOf("odia hit songs", "odia romantic melody", "latest odia music")),
        LanguageOption("Urdu", "Urdu", "اردو", listOf("urdu ghazal sufi songs", "coke studio urdu hits", "urdu indie acoustic")),
        LanguageOption("Bhojpuri", "Bhojpuri", "भोजपुरी", listOf("bhojpuri hit songs", "bhojpuri melody tracks")),
        LanguageOption("Rajasthani", "Rajasthani", "राजस्थानी", listOf("rajasthani folk fusion songs", "marwari folk music")),
        LanguageOption("Haryanvi", "Haryanvi", "हरियाणवी", listOf("haryanvi hit songs", "latest haryanvi music"))
    )

    val ARTISTS_BY_LANGUAGE: Map<String, List<CuratedArtistOption>> = mapOf(
        "English" to listOf(
            CuratedArtistOption("The Weeknd", "English", "R&B • Synth-Pop", 0xFF8B1E3F),
            CuratedArtistOption("Taylor Swift", "English", "Pop • Storytelling", 0xFF5D4B8A),
            CuratedArtistOption("Ed Sheeran", "English", "Acoustic • Pop", 0xFF2E6F4E),
            CuratedArtistOption("Billie Eilish", "English", "Alt-Pop • Dark", 0xFF335C67),
            CuratedArtistOption("Coldplay", "English", "Alt-Rock • Anthems", 0xFF3A5A8C),
            CuratedArtistOption("Dua Lipa", "English", "Dance • Disco Pop", 0xFF7A3E65),
            CuratedArtistOption("Bruno Mars", "English", "Funk • Soul Pop", 0xFF8C5327),
            CuratedArtistOption("Arctic Monkeys", "English", "Indie Rock", 0xFF42525E),
            CuratedArtistOption("Ariana Grande", "English", "Pop • R&B", 0xFF6A4870),
            CuratedArtistOption("Imagine Dragons", "English", "Pop Rock", 0xFF34566C),
            CuratedArtistOption("Sabrina Carpenter", "English", "Pop", 0xFF764C54),
            CuratedArtistOption("Charlie Puth", "English", "Pop • Synth", 0xFF2E5C4E)
        ),
        "Hindi" to listOf(
            CuratedArtistOption("Arijit Singh", "Hindi", "Soul • Romantic", 0xFF245C46),
            CuratedArtistOption("Shreya Ghoshal", "Hindi", "Melody • Classical", 0xFF6B3D70),
            CuratedArtistOption("Pritam", "Hindi", "Bollywood • Pop", 0xFF2F5E8E),
            CuratedArtistOption("Atif Aslam", "Hindi", "Sufi • Pop Ballads", 0xFF4F5D75),
            CuratedArtistOption("Jubin Nautiyal", "Hindi", "Acoustic • Soft", 0xFF5E4A36),
            CuratedArtistOption("Sonu Nigam", "Hindi", "Evergreen • Playback", 0xFF7B3E4B),
            CuratedArtistOption("Vishal-Shekhar", "Hindi", "Party • Dance", 0xFF356859),
            CuratedArtistOption("Anuv Jain", "Hindi", "Hindi Indie", 0xFF4D6A57),
            CuratedArtistOption("KK", "Hindi", "Timeless • Rock Ballads", 0xFF3E4D6B),
            CuratedArtistOption("Sunidhi Chauhan", "Hindi", "Powerhouse • Pop", 0xFF783D5C),
            CuratedArtistOption("Darshan Raval", "Hindi", "Romantic Indie", 0xFF3A6252),
            CuratedArtistOption("Armaan Malik", "Hindi", "Pop • Acoustic", 0xFF465F78)
        ),
        "Bengali" to listOf(
            CuratedArtistOption("Anupam Roy", "Bengali", "Adhunik • Indie", 0xFF2E6651),
            CuratedArtistOption("Rupam Islam", "Bengali", "Fossils • Bangla Rock", 0xFF7A2E3A),
            CuratedArtistOption("Iman Chakraborty", "Bengali", "Folk • Adhunik", 0xFF5F4878),
            CuratedArtistOption("Arijit Singh", "Bengali", "Bangla Film • Soul", 0xFF2B5B4A),
            CuratedArtistOption("Shreya Ghoshal", "Bengali", "Bangla Melody", 0xFF704264),
            CuratedArtistOption("Anjan Dutt", "Bengali", "Acoustic • Urban", 0xFF485A6A),
            CuratedArtistOption("Nachiketa", "Bengali", "Jibonmukhi • Classic", 0xFF6E5734),
            CuratedArtistOption("Lagnajita Chakraborty", "Bengali", "Indie • Soft Pop", 0xFF3D6870),
            CuratedArtistOption("Somlata Acharyya", "Bengali", "Contemporary Bangla", 0xFF5D4670),
            CuratedArtistOption("Monali Thakur", "Bengali", "Pop • Playback", 0xFF744254),
            CuratedArtistOption("Babul Supriyo", "Bengali", "Evergreen Bangla", 0xFF3C5F4C),
            CuratedArtistOption("Srikanto Acharya", "Bengali", "Adhunik • Rabindra", 0xFF4B556E)
        ),
        "Assamese" to listOf(
            CuratedArtistOption("Zubeen Garg", "Assamese", "Assamese Pop & Bihu", 0xFF2A624B),
            CuratedArtistOption("Papon", "Assamese", "Folk Fusion • Indie", 0xFF3F5B78),
            CuratedArtistOption("Deeplina Deka", "Assamese", "Modern Assamese", 0xFF76435E),
            CuratedArtistOption("Shankuraj Konwar", "Assamese", "Assamese Alt-Indie", 0xFF564B7A),
            CuratedArtistOption("Neel Akash", "Assamese", "Romantic • Bihu", 0xFF386B5D),
            CuratedArtistOption("Zublee Baruah", "Assamese", "Folk • Playback", 0xFF7A5638),
            CuratedArtistOption("Bhupen Hazarika", "Assamese", "Timeless Legend", 0xFF4E5B45),
            CuratedArtistOption("Babu Boruah", "Assamese", "Bihu • Modern", 0xFF3D5E70),
            CuratedArtistOption("Dikshu Sarma", "Assamese", "Melody • Pop", 0xFF6E4752),
            CuratedArtistOption("Achurjya Borpatra", "Assamese", "Modern Assamese", 0xFF4A6647)
        ),
        "Telugu" to listOf(
            CuratedArtistOption("Sid Sriram", "Telugu", "Soulful Melody", 0xFF3B5E82),
            CuratedArtistOption("Devi Sri Prasad", "Telugu", "Mass & Melody", 0xFF78453B),
            CuratedArtistOption("Thaman S", "Telugu", "High-Energy Chart", 0xFF2D6551),
            CuratedArtistOption("Anirudh Ravichander", "Telugu", "Tollywood Beats", 0xFF643B70),
            CuratedArtistOption("Armaan Malik", "Telugu", "Romantic Pop", 0xFF4B6273),
            CuratedArtistOption("Shreya Ghoshal", "Telugu", "Classical & Film", 0xFF6B3E5E),
            CuratedArtistOption("Sunitha", "Telugu", "Melodic Playback", 0xFF526646),
            CuratedArtistOption("Karthik", "Telugu", "Breezy Melodies", 0xFF385E70),
            CuratedArtistOption("S.P. Balasubrahmanyam", "Telugu", "Evergreen Legend", 0xFF69483B),
            CuratedArtistOption("Mangli", "Telugu", "Folk & Mass", 0xFF6B3D54)
        ),
        "Tamil" to listOf(
            CuratedArtistOption("Anirudh Ravichander", "Tamil", "Kollywood Hits", 0xFF2E5C78),
            CuratedArtistOption("A.R. Rahman", "Tamil", "Maestro • World", 0xFF356B52),
            CuratedArtistOption("Yuvan Shankar Raja", "Tamil", "Cult • Electronic", 0xFF6E435A),
            CuratedArtistOption("Sid Sriram", "Tamil", "Romantic • Carnatic", 0xFF4E5B88),
            CuratedArtistOption("Harris Jayaraj", "Tamil", "Breezy Melodies", 0xFF466964),
            CuratedArtistOption("G.V. Prakash", "Tamil", "Indie & Film", 0xFF76543A),
            CuratedArtistOption("Pradeep Kumar", "Tamil", "Acoustic Soul", 0xFF515E49),
            CuratedArtistOption("Chinmayi Sripada", "Tamil", "Classical • Melody", 0xFF6E3F62),
            CuratedArtistOption("Santhosh Narayanan", "Tamil", "Folk • Experimental", 0xFF445E58),
            CuratedArtistOption("Ilaiyaraaja", "Tamil", "Isaignani Classics", 0xFF6E5338)
        ),
        "Kannada" to listOf(
            CuratedArtistOption("Sanjith Hegde", "Kannada", "Modern Kannada", 0xFF2F6452),
            CuratedArtistOption("Vijay Prakash", "Kannada", "Playback • Devotional", 0xFF5A4E78),
            CuratedArtistOption("Sonu Nigam", "Kannada", "Kannada Classics", 0xFF754354),
            CuratedArtistOption("Raghu Dixit", "Kannada", "Folk Rock", 0xFF785838),
            CuratedArtistOption("Vasuki Vaibhav", "Kannada", "Indie • Acoustic", 0xFF3C6373),
            CuratedArtistOption("Armaan Malik", "Kannada", "Soft Pop", 0xFF4A634C),
            CuratedArtistOption("Chandan Shetty", "Kannada", "Rap • Party", 0xFF6B425E),
            CuratedArtistOption("Sanchari Vijay", "Kannada", "Soulful Tracks", 0xFF3B5A78),
            CuratedArtistOption("Rajesh Krishnan", "Kannada", "Evergreen Melodies", 0xFF5E523A)
        ),
        "Malayalam" to listOf(
            CuratedArtistOption("Vineeth Sreenivasan", "Malayalam", "Warm Melodies", 0xFF2D6654),
            CuratedArtistOption("Sithara Krishnakumar", "Malayalam", "Classical & Indie", 0xFF6A3F63),
            CuratedArtistOption("Vijay Yesudas", "Malayalam", "Playback Soul", 0xFF3D5A7A),
            CuratedArtistOption("Thaikkudam Bridge", "Malayalam", "Folk Rock Fusion", 0xFF734D3A),
            CuratedArtistOption("K.S. Chithra", "Malayalam", "Evergreen Classics", 0xFF564B76),
            CuratedArtistOption("Shaan Rahman", "Malayalam", "Feel-Good Beats", 0xFF41685E),
            CuratedArtistOption("K.J. Yesudas", "Malayalam", "Timeless Classical", 0xFF4E5B6E),
            CuratedArtistOption("Job Kurian", "Malayalam", "Indie Folk", 0xFF69483B),
            CuratedArtistOption("Sushin Shyam", "Malayalam", "Synth • Modern", 0xFF3C5F4C)
        ),
        "Marathi" to listOf(
            CuratedArtistOption("Ajay-Atul", "Marathi", "Epic & Folk", 0xFF784B32),
            CuratedArtistOption("Bela Shende", "Marathi", "Lavani & Melody", 0xFF6A3D61),
            CuratedArtistOption("Shankar Mahadevan", "Marathi", "Classical & Film", 0xFF2E5C78),
            CuratedArtistOption("Swapnil Bandodkar", "Marathi", "Romantic Pop", 0xFF356953),
            CuratedArtistOption("Avadhoot Gupte", "Marathi", "Energetic Beats", 0xFF544B78),
            CuratedArtistOption("Adarsh Shinde", "Marathi", "Lokgeet • Anthems", 0xFF5F5B3D),
            CuratedArtistOption("Vaishali Samant", "Marathi", "Dance • Playback", 0xFF744254),
            CuratedArtistOption("Aarya Ambekar", "Marathi", "Melody • Classical", 0xFF465E70),
            CuratedArtistOption("Saleel Kulkarni", "Marathi", "Bhavgeet • Acoustic", 0xFF3E634D)
        ),
        "Punjabi" to listOf(
            CuratedArtistOption("Diljit Dosanjh", "Punjabi", "Global Punjabi Pop", 0xFF2E664E),
            CuratedArtistOption("AP Dhillon", "Punjabi", "Synth • R&B Punjabi", 0xFF5A4578),
            CuratedArtistOption("Karan Aujla", "Punjabi", "Hip-Hop • Beats", 0xFF784B36),
            CuratedArtistOption("Sidhu Moose Wala", "Punjabi", "Rap & Folk", 0xFF42546A),
            CuratedArtistOption("Shubh", "Punjabi", "Chill Rap", 0xFF346270),
            CuratedArtistOption("B Praak", "Punjabi", "Emotional Ballads", 0xFF6E3E4E),
            CuratedArtistOption("Harrdy Sandhu", "Punjabi", "Pop • Dance", 0xFF3B6656),
            CuratedArtistOption("Guru Randhawa", "Punjabi", "Party Pop", 0xFF6B4C38),
            CuratedArtistOption("Ammy Virk", "Punjabi", "Romantic • Folk", 0xFF4A5B72),
            CuratedArtistOption("Talwiinder", "Punjabi", "Alt-R&B Punjabi", 0xFF5E4266)
        ),
        "Gujarati" to listOf(
            CuratedArtistOption("Aditya Gadhvi", "Gujarati", "Folk Fusion", 0xFF2F6450),
            CuratedArtistOption("Sachin-Jigar", "Gujarati", "Urban Gujarati", 0xFF465C7E),
            CuratedArtistOption("Jigardan Gadhavi", "Gujarati", "Acoustic Folk", 0xFF6F4D36),
            CuratedArtistOption("Kinjal Dave", "Gujarati", "Garba & Folk", 0xFF723E60),
            CuratedArtistOption("Kirtidan Gadhvi", "Gujarati", "Dayro & Devotional", 0xFF525F41),
            CuratedArtistOption("Osman Mir", "Gujarati", "Sufi • Classical", 0xFF385E70),
            CuratedArtistOption("Geeta Rabari", "Gujarati", "Folk Traditions", 0xFF6E4354)
        ),
        "Odia" to listOf(
            CuratedArtistOption("Humane Sagar", "Odia", "Romantic Melody", 0xFF2D6552),
            CuratedArtistOption("Aseema Panda", "Odia", "Folk & Modern", 0xFF6E4360),
            CuratedArtistOption("Mantu Chhuria", "Odia", "Sambalpuri Hits", 0xFF735334),
            CuratedArtistOption("Ira Mohanty", "Odia", "Playback Classics", 0xFF465878),
            CuratedArtistOption("Diptirekha Padhi", "Odia", "Acoustic Soft", 0xFF49624B),
            CuratedArtistOption("Kuldeep Pattanaik", "Odia", "Modern Odia", 0xFF3C5F70),
            CuratedArtistOption("Ananya Sritam Nanda", "Odia", "Pop • Melody", 0xFF69425E)
        ),
        "Urdu" to listOf(
            CuratedArtistOption("Atif Aslam", "Urdu", "Coke Studio & Pop", 0xFF345E72),
            CuratedArtistOption("Rahat Fateh Ali Khan", "Urdu", "Qawwali • Sufi", 0xFF6B4258),
            CuratedArtistOption("Ali Sethi", "Urdu", "Ghazal • Fusion", 0xFF2E644F),
            CuratedArtistOption("Kaifi Khalil", "Urdu", "Indie Acoustic", 0xFF564B74),
            CuratedArtistOption("Hasan Raheem", "Urdu", "Lo-Fi • Indie R&B", 0xFF4F5E48),
            CuratedArtistOption("Nusrat Fateh Ali Khan", "Urdu", "Timeless Qawwali", 0xFF735338),
            CuratedArtistOption("Asim Azhar", "Urdu", "Pop Ballads", 0xFF3E5E76)
        ),
        "Bhojpuri" to listOf(
            CuratedArtistOption("Pawan Singh", "Bhojpuri", "Folk & Hits", 0xFF734A34),
            CuratedArtistOption("Khesari Lal Yadav", "Bhojpuri", "Dance & Melody", 0xFF336451),
            CuratedArtistOption("Kalpana Patowary", "Bhojpuri", "Traditional Folk", 0xFF693E5E),
            CuratedArtistOption("Shilpi Raj", "Bhojpuri", "Modern Folk", 0xFF465A76),
            CuratedArtistOption("Neelkamal Singh", "Bhojpuri", "Romantic Folk", 0xFF3D6150),
            CuratedArtistOption("Dinesh Lal Yadav", "Bhojpuri", "Folk Classics", 0xFF5E4E3A)
        ),
        "Rajasthani" to listOf(
            CuratedArtistOption("Mame Khan", "Rajasthani", "Manganiyar Folk", 0xFF7A5332),
            CuratedArtistOption("Swaroop Khan", "Rajasthani", "Desert Sufi", 0xFF386452),
            CuratedArtistOption("Kutle Khan", "Rajasthani", "Global Folk", 0xFF544B76),
            CuratedArtistOption("Rapperiya Baalam", "Rajasthani", "Marwari Fusion", 0xFF425E70),
            CuratedArtistOption("Seema Mishra", "Rajasthani", "Ghoomar & Folk", 0xFF6E3F5E)
        ),
        "Haryanvi" to listOf(
            CuratedArtistOption("Dhanda Nyoliwala", "Haryanvi", "Desi Hip-Hop", 0xFF3E5672),
            CuratedArtistOption("Masoom Sharma", "Haryanvi", "Haryanvi Hits", 0xFF744B34),
            CuratedArtistOption("Renuka Panwar", "Haryanvi", "Folk Pop", 0xFF6C3E5C),
            CuratedArtistOption("Gulzaar Chhaniwala", "Haryanvi", "Rap & Beats", 0xFF2E634F),
            CuratedArtistOption("Sapna Choudhary", "Haryanvi", "Folk Dance", 0xFF5E4266)
        )
    )

    fun artistsForLanguages(selectedLanguages: List<String>): List<CuratedArtistOption> {
        val active = selectedLanguages.ifEmpty { listOf("English", "Hindi") }
        val seenNames = HashSet<String>()
        val result = mutableListOf<CuratedArtistOption>()
        // Interleave round-robin across selected languages so mixed selections (e.g. Bengali + English) balance both at the top!
        val lists = active.map { lang -> ARTISTS_BY_LANGUAGE[lang].orEmpty() }
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        for (idx in 0 until maxLen) {
            for (langList in lists) {
                val item = langList.getOrNull(idx) ?: continue
                if (seenNames.add(item.name.lowercase())) {
                    result.add(item)
                }
            }
        }
        return result
    }
}
