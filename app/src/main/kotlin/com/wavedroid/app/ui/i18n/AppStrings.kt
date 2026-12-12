package com.wavedroid.app.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.wavedroid.app.domain.model.AppLanguage
import java.util.Locale

interface AppStrings {
    val isEnglish: Boolean
    val appName: String
    // Navigation & Common
    val homeTab: String
    val searchTab: String
    val libraryTab: String
    val back: String
    val close: String
    val cancel: String
    val save: String
    val create: String
    val delete: String
    val clear: String
    val play: String
    val shuffle: String
    val pause: String
    val next: String
    val previous: String
    val download: String
    val stop: String
    val retry: String
    val remove: String
    val reset: String
    val off: String
    val onlineBadge: String
    val selectAll: String
    val deselectAll: String
    val favoriteAction: String
    val optionsMenu: String
    val playingNow: String
    val goToSettings: String
    val loadingText: String
    val songsCountFn: (Int) -> String
    val addedToPlaylistMsgFn: (String) -> String
    val createdPlaylistWithTrackMsgFn: (String) -> String
    val addedNextMsgFn: (String) -> String
    val addedToQueueMsgFn: (String) -> String
    val radioStartedMsgFn: (String) -> String
    val favoritedMsgFn: (String) -> String
    val unfavoritedMsgFn: (String) -> String
    val queuedDownloadMsgFn: (String, String) -> String

    // Home
    val songRecognitionShortcut: String
    val downloadsShortcut: String
    val statsShortcut: String
    val settingsShortcut: String
    val favoritesQuick: String
    val songsQuick: String
    val playlistsQuick: String
    val recentQuick: String
    val discoverMusicTitle: String
    val exploreVibesTitle: String
    val listenRadio: String
    val tapToPlay: String
    val rediscoverTitle: String
    val rediscoverSubtitle: String
    val favoritesShelfTitle: String
    val recentlyPlayedTitle: String
    val recentlyAddedTitle: String
    val mostPlayedTitle: String
    val allSongsLink: String
    val searchMoreHint: String

    // Search & Filters & Format/Playlist Sheets
    val searchTitle: String
    val searchSubtitle: String
    val searchFieldHint: String
    val filterAndSort: String
    val durationFilterLabel: String
    val sortOrderLabel: String
    val noFilterMatches: String
    val resetFilters: String
    val recentSearchesTitle: String
    val tipsTitle: String
    val tipPlayTitle: String
    val tipPlayDesc: String
    val tipMenuTitle: String
    val tipMenuDesc: String
    val tipDownloadTitle: String
    val tipDownloadDesc: String
    val tipFilterTitle: String
    val tipFilterDesc: String
    val tipLinkTitle: String
    val tipLinkDesc: String
    val searchEmptyPrompt: String
    val noSearchResults: String
    val calculatingSizes: String
    val addToPlaylistOptional: String
    val libraryOnlyChip: String
    val chooseFormatTitle: String
    val playlistImportTitle: String
    val playlistNameLabel: String
    val offlineDownloadOptions: String
    val offlineFormatLabel: String
    val downloadOfflineSelectedFn: (Int) -> String
    val saveAsOnlinePlaylist: String
    val playPlaylistOnline: String
    val selectedOfTotalFn: (Int, Int) -> String
    val sharedLinkTitle: String
    val sharedLinkLoading: String

    // Shazam-style Song Recognizer
    val recognizerTitle: String
    val recognizerSubtitle: String
    val recognizerTapToStart: String
    val recognizerMatching: String
    val recognizerFound: String
    val recognizerNoMatch: String
    val recognizerError: String
    val recognizerPermissionNeeded: String
    val recognizerListenAgain: String
    val recognizerHistory: String
    val recognizerListeningFn: (Float) -> String

    // Library & Playlist Detail
    val libraryTitle: String
    val searchLibraryHint: String
    val multiSelect: String
    val sortAction: String
    val selectedCountFn: (Int) -> String
    val yourPlaylistsCountFn: (Int) -> String
    val songsCountHeaderFn: (Int) -> String
    val favoritesTitle: String
    val noFavoritesYet: String
    val noTracksForArtist: String
    val emptyLibraryHint: String
    val removeFromLibrary: String
    val playNextOption: String
    val addToQueueOption: String
    val startRadioOption: String
    val addToPlaylistOption: String
    val editMetadataOption: String
    val changeCoverOption: String
    val lyricsOption: String
    val trimRingtoneOption: String
    val downloadOfflineOption: String
    val newPlaylistTitle: String
    val createNewPlaylistAction: String
    val playlistNameField: String
    val playlistDescOptionalField: String
    val noPlaylistsYetHint: String
    val editTrackMetadataTitle: String
    val trackTitleField: String
    val artistField: String
    val albumField: String
    val deleteTrackTitle: String
    val deleteTracksBatchTitleFn: (Int) -> String
    val deleteConfirmTrack: String
    val deleteConfirmOnlineTrack: String
    val playlistDefaultTitle: String
    val editPlaylistAction: String
    val exportM3uAction: String
    val deletePlaylistAction: String
    val deletePlaylistConfirmTitle: String
    val deletePlaylistConfirmBody: String
    val filterInPlaylistHint: String
    val loadingPlaylist: String
    val emptyPlaylistHint: String
    val moveUp: String
    val moveDown: String
    val removeFromPlaylist: String
    val coverUpdatedMsg: String
    val coverUpdateFailedMsg: String

    // Full Player, Queue, Equalizer, Lyrics, Sleep Timer, Trimmer
    val minimizePlayer: String
    val queueLabel: String
    val speedLabel: String
    val equalizerLabel: String
    val lyricsLabel: String
    val sleepLabel: String
    val lyricsSavedMsg: String
    val upNextTitle: String
    val smartRadioTitle: String
    val smartRadioDesc: String
    val removeFromQueue: String
    val equalizerSheetTitle: String
    val equalizerSupportedDesc: String
    val equalizerUnsupportedDesc: String
    val audioEffectsTitle: String
    val bassBoostTitle: String
    val virtualizerTitle: String
    val loudnessTitle: String
    val lyricsSheetTitle: String
    val autoFetchLyrics: String
    val viewMode: String
    val editMode: String
    val lyricsFieldLabel: String
    val syncedLyricsHint: String
    val lyricsEmptyMsg: String
    val sleepTimerTitle: String
    val timerEndOfTrackStatus: String
    val timerRemainingFn: (String) -> String
    val timerOffStatus: String
    val endOfTrackChip: String
    val cancelTimer: String
    val playbackSpeedFn: (Float) -> String
    val trimSheetTitle: String
    val trimStartFn: (String) -> String
    val trimSelectedFn: (String) -> String
    val trimEndFn: (String) -> String
    val processingAudio: String
    val saveClip: String
    val setRingtone: String

    // Downloads & Stats
    val downloadQueueTitle: String
    val queueEmptyTitle: String
    val queueEmptyDesc: String
    val activeQueuedFn: (Int) -> String
    val failedCancelledFn: (Int) -> String
    val completedFn: (Int) -> String
    val queuedStatus: String
    val preparingFileStatus: String
    val savingFolderStatus: String
    val downloadFailedDefault: String
    val statsScreenTitle: String
    val listeningSummaryTitle: String
    val listeningTimeLabel: String
    val totalPlaysLabel: String
    val likedLabel: String
    val last7DaysTitle: String
    val topArtistsTitle: String
    val favoriteTracksTitle: String
    val playsSuffixFn: (Int) -> String
    val minutesShortFn: (Int) -> String

    // Settings
    val settingsTitle: String
    val languageCardTitle: String
    val languageCardSubtitle: String
    val languageSystem: String
    val languageTurkish: String
    val languageEnglish: String
    val engineCardTitle: String
    val engineCardSummary: String
    val ytAccountTitle: String
    val ytStatusConnected: String
    val ytStatusOptional: String
    val ytAccountDesc: String
    val ytRefreshSession: String
    val ytSignInBtn: String
    val ytImportCookiesBtn: String
    val ytSignOutBtn: String
    val ytSignInTitle: String
    val ytCookiesHintMissing: String
    val ytCookiesImportedMsg: String
    val ytCookiesInvalidMsg: String
    val ytSignedOutMsg: String
    val ytSavedMsg: String
    val defaultFormatTitle: String
    val defaultFormatSubtitle: String
    val storageLibraryTitle: String
    val saveFolderTitle: String
    val saveFolderDesc: String
    val scanLocalMusicBtn: String
    val scanningBtn: String
    val folderFilterBtn: String
    val folderFilterExcludedFn: (Int) -> String
    val folderFilterDialogTitle: String
    val folderFilterDialogEmpty: String
    val noAudioPermMsg: String
    val cacheSectionTitle: String
    val cacheUsedFn: (String, Int) -> String
    val clearCacheBtn: String
    val cacheClearedMsgFn: (String) -> String
    val appearanceCardTitle: String
    val themeModeLabel: String
    val themeColorLabel: String
    val customColorToggle: String
    val hexColorFieldLabel: String
    val applyHexBtn: String
    val invalidHexMsg: String
    val resetRedBtn: String
    val hueLabel: String
    val saturationLabel: String
    val lightnessLabel: String
    val amoledTitle: String
    val amoledDesc: String
    val dynamicColorTitle: String
    val dynamicColorDesc: String
    val adaptivePlayerTitle: String
    val adaptivePlayerDesc: String
    val crossfadeLabel: String
    val secondsShortFn: (Int) -> String
    val autoQueueTitle: String
    val autoQueueDesc: String
    val backupStatsTitle: String
    val exportPlaylistsBtn: String
    val listeningStatsBtn: String
    val updatesCardTitle: String
    val currentVersionFn: (String) -> String
    val checkForUpdatesBtn: String
    val checkingUpdatesBtn: String
    val updateAvailableTitleFn: (String) -> String
    val updateUpToDateMsg: String
    val updateDownloadApkBtn: String
    val updateReleasePageBtn: String
    val updateFailedMsg: String
    val footerNotice: String
}

object TurkishStrings : AppStrings {
    override val isEnglish = false
    override val appName = "WaveDroid"
    override val homeTab = "Ana Sayfa"
    override val searchTab = "Ara"
    override val libraryTab = "Kitaplığın"
    override val back = "Geri"
    override val close = "Kapat"
    override val cancel = "İptal"
    override val save = "Kaydet"
    override val create = "Oluştur"
    override val delete = "Sil"
    override val clear = "Temizle"
    override val play = "Çal"
    override val shuffle = "Karıştır"
    override val pause = "Duraklat"
    override val next = "Sonraki"
    override val previous = "Önceki"
    override val download = "İndir"
    override val stop = "Durdur"
    override val retry = "Tekrar Dene"
    override val remove = "Kaldır"
    override val reset = "Sıfırla"
    override val off = "Kapalı"
    override val onlineBadge = "ONLİNE"
    override val selectAll = "Tümünü Seç"
    override val deselectAll = "Temizle"
    override val favoriteAction = "Beğen"
    override val optionsMenu = "Seçenekler"
    override val playingNow = "Çalıyor"
    override val goToSettings = "Ayarlara Git"
    override val loadingText = "Yükleniyor..."
    override val songsCountFn: (Int) -> String = { "$it şarkı" }
    override val addedToPlaylistMsgFn: (String) -> String = { "\"$it\" listesine eklendi" }
    override val createdPlaylistWithTrackMsgFn: (String) -> String = { "\"$it\" oluşturuldu ve şarkı eklendi" }
    override val addedNextMsgFn: (String) -> String = { "\"$it\" sıradaki olarak eklendi" }
    override val addedToQueueMsgFn: (String) -> String = { "\"$it\" sıraya eklendi" }
    override val radioStartedMsgFn: (String) -> String = { "$it radyosu başlatıldı" }
    override val favoritedMsgFn: (String) -> String = { "\"$it\" beğenilenlere eklendi" }
    override val unfavoritedMsgFn: (String) -> String = { "\"$it\" beğenilenlerden çıkarıldı" }
    override val queuedDownloadMsgFn: (String, String) -> String = { title, label -> "\"$title\" kuyruğa eklendi ($label)" }

    override val songRecognitionShortcut = "Şarkı Tanı"
    override val downloadsShortcut = "İndirmeler"
    override val statsShortcut = "Dinleme Özeti"
    override val settingsShortcut = "Ayarlar"
    override val favoritesQuick = "Beğenilenler"
    override val songsQuick = "Şarkılar"
    override val playlistsQuick = "Çalma Listeleri"
    override val recentQuick = "Son Çalınanlar"
    override val discoverMusicTitle = "Müzik Keşfet"
    override val exploreVibesTitle = "Tarz & Ruh Hali Keşfi"
    override val listenRadio = "Radyo Başlat"
    override val tapToPlay = "Çalmak için dokunun"
    override val rediscoverTitle = "Yeniden Keşfet"
    override val rediscoverSubtitle = "Uzun zamandır çalmadığın yerel hazineler"
    override val favoritesShelfTitle = "Favorilerin"
    override val recentlyPlayedTitle = "Son Çaldıkların"
    override val recentlyAddedTitle = "Yeni Eklenenler"
    override val mostPlayedTitle = "En Çok Çaldıkların"
    override val allSongsLink = "Tümünü Gör"
    override val searchMoreHint = "Daha fazlasını aramak için dokun"

    override val searchTitle = "Ara"
    override val searchSubtitle = "Online şarkı, link ve çalma listesi keşfet"
    override val searchFieldHint = "Şarkı adı, sanatçı veya YouTube/Playlist linki"
    override val filterAndSort = "Filtre & Sırala"
    override val durationFilterLabel = "Süre Filtresi"
    override val sortOrderLabel = "Sıralama"
    override val noFilterMatches = "Seçili filtrelere uygun sonuç bulunamadı."
    override val resetFilters = "Filtreleri Sıfırla"
    override val recentSearchesTitle = "Son Aramalar"
    override val tipsTitle = "İpuçları"
    override val tipPlayTitle = "Hemen Online Dinle"
    override val tipPlayDesc = "Satıra dokunarak indirmeden ve depolama kullanmadan dinleyin."
    override val tipMenuTitle = "Listeye Ekle & Seçenekler (⋮)"
    override val tipMenuDesc = "Online şarkıları beğenilenlere ekleyin, çalma listesi oluşturun veya sıraya alın."
    override val tipDownloadTitle = "Çevrimdışı İndir (İndirme simgesi)"
    override val tipDownloadDesc = "İstediğiniz şarkıyı çevrimdışı dinlemek için M4A veya Opus olarak kaydedin."
    override val tipFilterTitle = "Filtre & Sırala"
    override val tipFilterDesc = "Süre, içerik türü (Müzik, Canlı, Remix, Akustik) ve popülerliğe göre daraltın."
    override val tipLinkTitle = "Link & Çalma Listesi"
    override val tipLinkDesc = "YouTube şarkı veya çalma listesi bağlantısı yapıştırıp anında çalma listesi oluşturun."
    override val searchEmptyPrompt = "Aramak istediğin şarkıyı yaz veya mikrofonla ortamdan tanı."
    override val noSearchResults = "Sonuç bulunamadı."
    override val calculatingSizes = "Dosya boyutları hesaplanıyor..."
    override val addToPlaylistOptional = "İndirince Çalma Listesine Ekle (İsteğe Bağlı)"
    override val libraryOnlyChip = "Sadece Kütüphane"
    override val chooseFormatTitle = "Format ve Kalite Seçin"
    override val playlistImportTitle = "YouTube Çalma Listesi"
    override val playlistNameLabel = "Çalma listesi adı"
    override val offlineDownloadOptions = "Çevrimdışı İndir (M4A / Opus)"
    override val offlineFormatLabel = "Çevrimdışı İndirme Formatı"
    override val downloadOfflineSelectedFn: (Int) -> String = { "Çevrimdışı İndir ($it)" }
    override val saveAsOnlinePlaylist = "Online Listeye Kaydet"
    override val playPlaylistOnline = "Online Dinle"
    override val selectedOfTotalFn: (Int, Int) -> String = { sel, total -> "$sel / $total seçili" }
    override val sharedLinkTitle = "Paylaşılan Bağlantı"
    override val sharedLinkLoading = "Bilgiler yükleniyor..."

    override val recognizerTitle = "Şarkıyı Tanı"
    override val recognizerSubtitle = "Etrafında çalan müziği dinle ve WaveDroid'de aç"
    override val recognizerTapToStart = "Dinlemeye başlamak için mikrofona dokun"
    override val recognizerMatching = "Ses parmak izi eşleştiriliyor..."
    override val recognizerFound = "Şarkı bulundu!"
    override val recognizerNoMatch = "Şarkı tanınamadı. Müziğe daha yakın tutup tekrar dene."
    override val recognizerError = "Tanıma hatası"
    override val recognizerPermissionNeeded = "Şarkıyı dinlemek için mikrofon izni gerekli."
    override val recognizerListenAgain = "Tekrar Dinle"
    override val recognizerHistory = "Son Tanınanlar"
    override val recognizerListeningFn: (Float) -> String = { sec -> String.format(Locale.US, "Dinleniyor... %.1f sn", sec) }

    override val libraryTitle = "Kitaplığın"
    override val searchLibraryHint = "Kütüphanede ara..."
    override val multiSelect = "Çoklu Seçim"
    override val sortAction = "Sırala"
    override val selectedCountFn: (Int) -> String = { "$it seçili" }
    override val yourPlaylistsCountFn: (Int) -> String = { "Çalma Listelerin ($it)" }
    override val songsCountHeaderFn: (Int) -> String = { "Şarkılar ($it)" }
    override val favoritesTitle = "Beğenilen Şarkılar"
    override val noFavoritesYet = "Henüz beğendiğiniz bir şarkı yok."
    override val noTracksForArtist = "Kütüphanede henüz şarkı yok."
    override val emptyLibraryHint = "Henüz şarkı yok. Ara sekmesinden online şarkıları beğenip listene ekleyebilir, çevrimdışı indirebilir veya Ayarlar'dan cihazdaki müzikleri tarayabilirsin."
    override val removeFromLibrary = "Kitaplıktan Kaldır"
    override val playNextOption = "Sıradaki olarak çal"
    override val addToQueueOption = "Sıraya ekle"
    override val startRadioOption = "Benzer Şarkılarla Radyo"
    override val addToPlaylistOption = "Çalma listesine ekle"
    override val editMetadataOption = "Bilgileri düzenle"
    override val changeCoverOption = "Kapak fotoğrafını değiştir"
    override val lyricsOption = "Şarkı sözleri"
    override val trimRingtoneOption = "Kırp / Zil sesi yap"
    override val downloadOfflineOption = "Çevrimdışı indir"
    override val newPlaylistTitle = "Yeni Çalma Listesi"
    override val createNewPlaylistAction = "Yeni Çalma Listesi Oluştur"
    override val playlistNameField = "Liste adı"
    override val playlistDescOptionalField = "Açıklama (isteğe bağlı)"
    override val noPlaylistsYetHint = "Henüz bir çalma listeniz yok. Yukarıdan yeni bir liste oluşturabilirsiniz."
    override val editTrackMetadataTitle = "Şarkı Bilgilerini Düzenle"
    override val trackTitleField = "Şarkı adı"
    override val artistField = "Sanatçı"
    override val albumField = "Albüm"
    override val deleteTrackTitle = "Şarkıyı Sil"
    override val deleteTracksBatchTitleFn: (Int) -> String = { "$it Şarkıyı Sil" }
    override val deleteConfirmTrack = "Bu parça cihazınızdan ve kitaplıktan kaldırılsın mı?"
    override val deleteConfirmOnlineTrack = "Bu online parça kitaplıktan kaldırılsın mı?"
    override val playlistDefaultTitle = "Çalma Listesi"
    override val editPlaylistAction = "Listeyi Düzenle"
    override val exportM3uAction = "M3U Olarak Dışa Aktar"
    override val deletePlaylistAction = "Listeyi Sil"
    override val deletePlaylistConfirmTitle = "Çalma Listesini Sil"
    override val deletePlaylistConfirmBody = "Bu çalma listesi silinsin mi? Şarkılarınız kütüphanede kalmaya devam eder."
    override val filterInPlaylistHint = "Liste içinde ara..."
    override val loadingPlaylist = "Çalma listesi yükleniyor..."
    override val emptyPlaylistHint = "Bu çalma listesinde henüz şarkı yok."
    override val moveUp = "Yukarı taşı"
    override val moveDown = "Aşağı taşı"
    override val removeFromPlaylist = "Listeden çıkar"
    override val coverUpdatedMsg = "Kapak fotoğrafı güncellendi"
    override val coverUpdateFailedMsg = "Kapak güncellenemedi"

    override val minimizePlayer = "Küçült"
    override val queueLabel = "Sıra"
    override val speedLabel = "Hız"
    override val equalizerLabel = "Ekolayzer"
    override val lyricsLabel = "Sözler"
    override val sleepLabel = "Uyku"
    override val lyricsSavedMsg = "Şarkı sözleri kaydedildi"
    override val upNextTitle = "Sıradakiler"
    override val smartRadioTitle = "Akıllı Radyo (Otomatik Sıra)"
    override val smartRadioDesc = "Liste bitince benzer şarkıları otomatik ekle"
    override val removeFromQueue = "Sıradan çıkar"
    override val equalizerSheetTitle = "Ekolayzer & Ses Efektleri"
    override val equalizerSupportedDesc = "Ses frekanslarını ve efektleri özelleştirin"
    override val equalizerUnsupportedDesc = "Önce bir parça oynatın veya cihaz desteklemiyor"
    override val audioEffectsTitle = "Ses Efektleri"
    override val bassBoostTitle = "Bas Güçlendirme (Bass Boost)"
    override val virtualizerTitle = "Surround / Sanallaştırıcı"
    override val loudnessTitle = "Ses Dengeleme (Normalizasyon)"
    override val lyricsSheetTitle = "Şarkı Sözleri"
    override val autoFetchLyrics = "Otomatik Bul"
    override val viewMode = "Görüntüle"
    override val editMode = "Düzenle"
    override val lyricsFieldLabel = "Şarkı sözlerini veya [00:15.00] LRC metnini girin"
    override val syncedLyricsHint = "Senkronize sözler • Satıra dokunarak o saniyeye sarabilirsiniz"
    override val lyricsEmptyMsg = "Kayıtlı şarkı sözü yok. 'Otomatik Bul' ile senkronize sözleri çekebilir veya 'Düzenle'ye basıp kendiniz ekleyebilirsiniz."
    override val sleepTimerTitle = "Uyku Zamanlayıcısı & Hız"
    override val timerEndOfTrackStatus = "Aktif: Bu şarkının sonunda duraklatılacak"
    override val timerRemainingFn: (String) -> String = { "Kalan süre: $it" }
    override val timerOffStatus = "Zamanlayıcı kapalı"
    override val endOfTrackChip = "Şarkı sonu"
    override val cancelTimer = "Zamanlayıcıyı İptal Et"
    override val playbackSpeedFn: (Float) -> String = { String.format(Locale.US, "Çalma Hızı: %.2fx", it) }
    override val trimSheetTitle = "Ses Kırp & Zil Sesi Yap"
    override val trimStartFn: (String) -> String = { "Başlangıç: $it" }
    override val trimSelectedFn: (String) -> String = { "Seçili: $it" }
    override val trimEndFn: (String) -> String = { "Bitiş: $it" }
    override val processingAudio = "Ses işleniyor..."
    override val saveClip = "Klip Kaydet"
    override val setRingtone = "Zil Sesi Yap"

    override val downloadQueueTitle = "İndirme Kuyruğu"
    override val queueEmptyTitle = "İndirme kuyruğu boş"
    override val queueEmptyDesc = "Ara ekranından indirme simgesiyle şarkıları ve çalma listelerini kuyruğa ekleyebilirsiniz."
    override val activeQueuedFn: (Int) -> String = { "Aktif ve Sırada ($it)" }
    override val failedCancelledFn: (Int) -> String = { "Hatalı / İptal ($it)" }
    override val completedFn: (Int) -> String = { "Tamamlananlar ($it)" }
    override val queuedStatus = "Sırada bekliyor..."
    override val preparingFileStatus = "Dosya hazırlanıyor..."
    override val savingFolderStatus = "Music/WaveDroid klasörüne kaydediliyor..."
    override val downloadFailedDefault = "İndirilemedi"
    override val statsScreenTitle = "WaveDroid Özet"
    override val listeningSummaryTitle = "Dinleme Özeti"
    override val listeningTimeLabel = "Dinleme Süresi"
    override val totalPlaysLabel = "Toplam Çalma"
    override val likedLabel = "Beğenilen"
    override val last7DaysTitle = "Son 7 Gün Aktivitesi"
    override val topArtistsTitle = "En Çok Dinlenen Sanatçılar"
    override val favoriteTracksTitle = "Favori Parçaların"
    override val playsSuffixFn: (Int) -> String = { "$it çalma" }
    override val minutesShortFn: (Int) -> String = { "$it dk" }

    override val settingsTitle = "Ayarlar"
    override val languageCardTitle = "Uygulama Dili / Language"
    override val languageCardSubtitle = "Arayüz dilini anında değiştirin"
    override val languageSystem = "Sistem"
    override val languageTurkish = "Türkçe"
    override val languageEnglish = "English"
    override val engineCardTitle = "Akış ve İndirme Motoru"
    override val engineCardSummary = "NewPipe Extractor + Media3 OkHttp • Doğrudan M4A / Opus (Hafif Motor)"
    override val ytAccountTitle = "YouTube Hesabı"
    override val ytStatusConnected = "Durum: Bağlı"
    override val ytStatusOptional = "Durum: Bağlı değil (Opsiyonel)"
    override val ytAccountDesc = "YouTube bot doğrulaması veya yaş/oturum kısıtlaması istediğinde giriş yapabilirsin. Çerezler yalnızca cihazında tutulur."
    override val ytRefreshSession = "Oturumu Yenile"
    override val ytSignInBtn = "YouTube ile Giriş Yap"
    override val ytImportCookiesBtn = "cookies.txt İçe Aktar"
    override val ytSignOutBtn = "Çıkış Yap"
    override val ytSignInTitle = "YouTube ile Giriş Yap"
    override val ytCookiesHintMissing = "Henüz YouTube oturumu algılanmadı. Önce sayfadan giriş yap."
    override val ytCookiesImportedMsg = "YouTube cookies.txt içe aktarıldı."
    override val ytCookiesInvalidMsg = "Geçerli bir YouTube Netscape cookies.txt dosyası seçilmedi."
    override val ytSignedOutMsg = "YouTube oturumu temizlendi."
    override val ytSavedMsg = "YouTube oturumu kaydedildi."
    override val defaultFormatTitle = "Varsayılan İndirme Formatı"
    override val defaultFormatSubtitle = "Hızlı indirme ve toplu listelerde kullanılacak format"
    override val storageLibraryTitle = "Depolama, Önbellek ve Yerel Kütüphane"
    override val saveFolderTitle = "Kayıt Klasörü: Music/WaveDroid/"
    override val saveFolderDesc = "İndirilen tüm müzikler genel Müzik klasöründe saklanır."
    override val scanLocalMusicBtn = "Cihazdaki Yerel Müzikleri Tara"
    override val scanningBtn = "Taranıyor..."
    override val folderFilterBtn = "Klasör Filtresi (Hariç Tutulanlar)"
    override val folderFilterExcludedFn: (Int) -> String = { "Klasör Filtresi ($it hariç)" }
    override val folderFilterDialogTitle = "Tarama Dışı Klasörler"
    override val folderFilterDialogEmpty = "Cihazda başka ses klasörü bulunamadı."
    override val noAudioPermMsg = "Cihazdaki müzikleri taramak için medya okuma izni gerekli."
    override val cacheSectionTitle = "Akıllı Akış Önbelleği"
    override val cacheUsedFn: (String, Int) -> String = { used, limit -> "Kullanılan: $used / Limit: $limit MB (değişiklik sonraki açılışta uygulanır)" }
    override val clearCacheBtn = "Önbelleği Temizle"
    override val cacheClearedMsgFn: (String) -> String = { "Önbellek temizlendi ($it)" }
    override val appearanceCardTitle = "Oynatıcı ve Görünüm"
    override val themeModeLabel = "Tema Modu"
    override val themeColorLabel = "Tema Rengi"
    override val customColorToggle = "Özel Renk Ayarla"
    override val hexColorFieldLabel = "Hex Renk Kodu (#RRGGBB)"
    override val applyHexBtn = "Uygula"
    override val invalidHexMsg = "Geçersiz HEX renk kodu. Örnek: #1E88E5"
    override val resetRedBtn = "Varsayılan Kırmızı"
    override val hueLabel = "Renk Tonu"
    override val saturationLabel = "Doygunluk"
    override val lightnessLabel = "Parlaklık"
    override val amoledTitle = "AMOLED Saf Siyah Tema"
    override val amoledDesc = "Koyu modda OLED ekranlar için tam siyah arka plan"
    override val dynamicColorTitle = "Material You Dinamik Renk"
    override val dynamicColorDesc = "Android 12+ duvar kağıdı renklerini kullan"
    override val adaptivePlayerTitle = "Kapak Rengine Göre Oynatıcı"
    override val adaptivePlayerDesc = "Tam ekran oynatıcı arka planını albüm kapağına göre renklendir"
    override val crossfadeLabel = "Çapraz Geçiş (Crossfade)"
    override val secondsShortFn: (Int) -> String = { "$it sn" }
    override val autoQueueTitle = "Akıllı Radyo / Otomatik Sıra"
    override val autoQueueDesc = "Sıra bitince benzer parçalarla devam et"
    override val backupStatsTitle = "Yedekleme ve İstatistikler"
    override val exportPlaylistsBtn = "Çalma Listelerini JSON Olarak Yedekle"
    override val listeningStatsBtn = "Dinleme Özeti (İstatistikler)"
    override val updatesCardTitle = "Güncellemeler & Hakkında"
    override val currentVersionFn: (String) -> String = { "Mevcut sürüm: v$it • Açık Kaynak (GPL-3.0)" }
    override val checkForUpdatesBtn = "Güncellemeleri Denetle"
    override val checkingUpdatesBtn = "Denetleniyor..."
    override val updateAvailableTitleFn: (String) -> String = { "Yeni Sürüm Mevcut: v$it" }
    override val updateUpToDateMsg = "WaveDroid güncel! En son sürümü kullanıyorsun."
    override val updateDownloadApkBtn = "APK İndir"
    override val updateReleasePageBtn = "GitHub Sayfası"
    override val updateFailedMsg = "Güncelleme kontrol edilemedi"
    override val footerNotice = "WaveDroid v%s • Tamamen açık kaynak (GPL-3.0)"
}

object EnglishStrings : AppStrings {
    override val isEnglish = true
    override val appName = "WaveDroid"
    override val homeTab = "Home"
    override val searchTab = "Search"
    override val libraryTab = "Library"
    override val back = "Back"
    override val close = "Close"
    override val cancel = "Cancel"
    override val save = "Save"
    override val create = "Create"
    override val delete = "Delete"
    override val clear = "Clear"
    override val play = "Play"
    override val shuffle = "Shuffle"
    override val pause = "Pause"
    override val next = "Next"
    override val previous = "Previous"
    override val download = "Download"
    override val stop = "Stop"
    override val retry = "Retry"
    override val remove = "Remove"
    override val reset = "Reset"
    override val off = "Off"
    override val onlineBadge = "ONLINE"
    override val selectAll = "Select All"
    override val deselectAll = "Clear"
    override val favoriteAction = "Favorite"
    override val optionsMenu = "Options"
    override val playingNow = "Playing"
    override val goToSettings = "Open Settings"
    override val loadingText = "Loading..."
    override val songsCountFn: (Int) -> String = { "$it songs" }
    override val addedToPlaylistMsgFn: (String) -> String = { "Added to \"$it\"" }
    override val createdPlaylistWithTrackMsgFn: (String) -> String = { "Created \"$it\" and added track" }
    override val addedNextMsgFn: (String) -> String = { "\"$it\" will play next" }
    override val addedToQueueMsgFn: (String) -> String = { "Added \"$it\" to queue" }
    override val radioStartedMsgFn: (String) -> String = { "Started $it Radio" }
    override val favoritedMsgFn: (String) -> String = { "Added \"$it\" to favorites" }
    override val unfavoritedMsgFn: (String) -> String = { "Removed \"$it\" from favorites" }
    override val queuedDownloadMsgFn: (String, String) -> String = { title, label -> "Queued \"$title\" ($label)" }

    override val songRecognitionShortcut = "Identify Song"
    override val downloadsShortcut = "Downloads"
    override val statsShortcut = "Listening Stats"
    override val settingsShortcut = "Settings"
    override val favoritesQuick = "Favorites"
    override val songsQuick = "Songs"
    override val playlistsQuick = "Playlists"
    override val recentQuick = "Recently Played"
    override val discoverMusicTitle = "Discover Music"
    override val exploreVibesTitle = "Explore Moods & Vibes"
    override val listenRadio = "Start Radio"
    override val tapToPlay = "Tap to play"
    override val rediscoverTitle = "Rediscover"
    override val rediscoverSubtitle = "Local gems you haven't played recently"
    override val favoritesShelfTitle = "Your Favorites"
    override val recentlyPlayedTitle = "Recently Played"
    override val recentlyAddedTitle = "Recently Added"
    override val mostPlayedTitle = "Most Played"
    override val allSongsLink = "See All"
    override val searchMoreHint = "Tap to search more"

    override val searchTitle = "Search"
    override val searchSubtitle = "Discover online songs, links, and playlists"
    override val searchFieldHint = "Song title, artist, or YouTube/Playlist link"
    override val filterAndSort = "Filter & Sort"
    override val durationFilterLabel = "Duration Filter"
    override val sortOrderLabel = "Sort Order"
    override val noFilterMatches = "No results match the selected filters."
    override val resetFilters = "Reset Filters"
    override val recentSearchesTitle = "Recent Searches"
    override val tipsTitle = "Tips"
    override val tipPlayTitle = "Stream Instantly Online"
    override val tipPlayDesc = "Tap any row to play without downloading or using device storage."
    override val tipMenuTitle = "Add to Playlist & Options (⋮)"
    override val tipMenuDesc = "Favorite online songs, create playlists, start radio, or queue tracks."
    override val tipDownloadTitle = "Save Offline (Download icon)"
    override val tipDownloadDesc = "Save any track for offline playback in native M4A or Opus format."
    override val tipFilterTitle = "Filter & Sort"
    override val tipFilterDesc = "Narrow results by duration, content type (Music, Live, Remix, Acoustic), or views."
    override val tipLinkTitle = "Links & Playlists"
    override val tipLinkDesc = "Paste a YouTube song or playlist link to inspect and import it immediately."
    override val searchEmptyPrompt = "Type a song to search or tap the mic to recognize music around you."
    override val noSearchResults = "No results found."
    override val calculatingSizes = "Calculating audio sizes..."
    override val addToPlaylistOptional = "Add to Playlist After Download (Optional)"
    override val libraryOnlyChip = "Library Only"
    override val chooseFormatTitle = "Choose Format & Quality"
    override val playlistImportTitle = "YouTube Playlist"
    override val playlistNameLabel = "Playlist name"
    override val offlineDownloadOptions = "Download Offline (M4A / Opus)"
    override val offlineFormatLabel = "Offline Download Format"
    override val downloadOfflineSelectedFn: (Int) -> String = { "Download Offline ($it)" }
    override val saveAsOnlinePlaylist = "Save as Online Playlist"
    override val playPlaylistOnline = "Play Online"
    override val selectedOfTotalFn: (Int, Int) -> String = { sel, total -> "$sel / $total selected" }
    override val sharedLinkTitle = "Shared Link"
    override val sharedLinkLoading = "Loading details..."

    override val recognizerTitle = "Identify Song"
    override val recognizerSubtitle = "Listen to music playing around you and open it in WaveDroid"
    override val recognizerTapToStart = "Tap the microphone to start listening"
    override val recognizerMatching = "Matching acoustic fingerprint..."
    override val recognizerFound = "Song identified!"
    override val recognizerNoMatch = "No match found. Hold closer to the music and try again."
    override val recognizerError = "Recognition error"
    override val recognizerPermissionNeeded = "Microphone permission is required to listen to music."
    override val recognizerListenAgain = "Listen Again"
    override val recognizerHistory = "Recently Identified"
    override val recognizerListeningFn: (Float) -> String = { sec -> String.format(Locale.US, "Listening... %.1fs", sec) }

    override val libraryTitle = "Library"
    override val searchLibraryHint = "Search library..."
    override val multiSelect = "Multi-select"
    override val sortAction = "Sort"
    override val selectedCountFn: (Int) -> String = { "$it selected" }
    override val yourPlaylistsCountFn: (Int) -> String = { "Your Playlists ($it)" }
    override val songsCountHeaderFn: (Int) -> String = { "Songs ($it)" }
    override val favoritesTitle = "Liked Songs"
    override val noFavoritesYet = "No favorite songs yet."
    override val noTracksForArtist = "No tracks in your library yet."
    override val emptyLibraryHint = "No songs yet. Favorite or add online songs from Search, download offline, or scan local music in Settings."
    override val removeFromLibrary = "Remove from Library"
    override val playNextOption = "Play next"
    override val addToQueueOption = "Add to queue"
    override val startRadioOption = "Start Radio"
    override val addToPlaylistOption = "Add to playlist"
    override val editMetadataOption = "Edit track info"
    override val changeCoverOption = "Change cover art"
    override val lyricsOption = "Lyrics"
    override val trimRingtoneOption = "Trim / Set as ringtone"
    override val downloadOfflineOption = "Download offline"
    override val newPlaylistTitle = "New Playlist"
    override val createNewPlaylistAction = "Create New Playlist"
    override val playlistNameField = "Playlist name"
    override val playlistDescOptionalField = "Description (optional)"
    override val noPlaylistsYetHint = "You don't have any playlists yet. Create one above."
    override val editTrackMetadataTitle = "Edit Track Info"
    override val trackTitleField = "Title"
    override val artistField = "Artist"
    override val albumField = "Album"
    override val deleteTrackTitle = "Delete Track"
    override val deleteTracksBatchTitleFn: (Int) -> String = { "Delete $it Tracks" }
    override val deleteConfirmTrack = "Remove this track from your device and library?"
    override val deleteConfirmOnlineTrack = "Remove this online track from your library?"
    override val playlistDefaultTitle = "Playlist"
    override val editPlaylistAction = "Edit Playlist"
    override val exportM3uAction = "Export as M3U"
    override val deletePlaylistAction = "Delete Playlist"
    override val deletePlaylistConfirmTitle = "Delete Playlist"
    override val deletePlaylistConfirmBody = "Delete this playlist? Your songs will stay in your library."
    override val filterInPlaylistHint = "Search inside playlist..."
    override val loadingPlaylist = "Loading playlist..."
    override val emptyPlaylistHint = "No songs in this playlist yet."
    override val moveUp = "Move up"
    override val moveDown = "Move down"
    override val removeFromPlaylist = "Remove from playlist"
    override val coverUpdatedMsg = "Cover artwork updated"
    override val coverUpdateFailedMsg = "Could not update cover"

    override val minimizePlayer = "Minimize"
    override val queueLabel = "Queue"
    override val speedLabel = "Speed"
    override val equalizerLabel = "Equalizer"
    override val lyricsLabel = "Lyrics"
    override val sleepLabel = "Sleep"
    override val lyricsSavedMsg = "Lyrics saved"
    override val upNextTitle = "Up Next"
    override val smartRadioTitle = "Smart Radio (Auto Queue)"
    override val smartRadioDesc = "Automatically append similar tracks when the queue ends"
    override val removeFromQueue = "Remove from queue"
    override val equalizerSheetTitle = "Equalizer & Audio Effects"
    override val equalizerSupportedDesc = "Customize frequency bands and audio effects"
    override val equalizerUnsupportedDesc = "Play a track first or not supported by this device"
    override val audioEffectsTitle = "Audio Effects"
    override val bassBoostTitle = "Bass Boost"
    override val virtualizerTitle = "Surround / Virtualizer"
    override val loudnessTitle = "Loudness Enhancer"
    override val lyricsSheetTitle = "Lyrics"
    override val autoFetchLyrics = "Auto-Fetch"
    override val viewMode = "View"
    override val editMode = "Edit"
    override val lyricsFieldLabel = "Enter lyrics or timed [00:15.00] LRC text"
    override val syncedLyricsHint = "Synced lyrics • Tap any line to jump to that timestamp"
    override val lyricsEmptyMsg = "No lyrics saved yet. Tap 'Auto-Fetch' to retrieve synced lyrics or 'Edit' to add your own."
    override val sleepTimerTitle = "Sleep Timer & Speed"
    override val timerEndOfTrackStatus = "Active: Will pause at the end of this track"
    override val timerRemainingFn: (String) -> String = { "Time remaining: $it" }
    override val timerOffStatus = "Timer is off"
    override val endOfTrackChip = "End of track"
    override val cancelTimer = "Cancel Timer"
    override val playbackSpeedFn: (Float) -> String = { String.format(Locale.US, "Playback Speed: %.2fx", it) }
    override val trimSheetTitle = "Trim Audio & Set Ringtone"
    override val trimStartFn: (String) -> String = { "Start: $it" }
    override val trimSelectedFn: (String) -> String = { "Selected: $it" }
    override val trimEndFn: (String) -> String = { "End: $it" }
    override val processingAudio = "Processing audio..."
    override val saveClip = "Save Clip"
    override val setRingtone = "Set Ringtone"

    override val downloadQueueTitle = "Download Queue"
    override val queueEmptyTitle = "Download queue is empty"
    override val queueEmptyDesc = "Tap the download icon in Search or Player to save tracks and playlists offline."
    override val activeQueuedFn: (Int) -> String = { "Active & Queued ($it)" }
    override val failedCancelledFn: (Int) -> String = { "Failed / Cancelled ($it)" }
    override val completedFn: (Int) -> String = { "Completed ($it)" }
    override val queuedStatus = "Waiting in queue..."
    override val preparingFileStatus = "Preparing audio file..."
    override val savingFolderStatus = "Saving to Music/WaveDroid/..."
    override val downloadFailedDefault = "Download failed"
    override val statsScreenTitle = "WaveDroid Wrapped"
    override val listeningSummaryTitle = "Listening Summary"
    override val listeningTimeLabel = "Listening Time"
    override val totalPlaysLabel = "Total Plays"
    override val likedLabel = "Favorites"
    override val last7DaysTitle = "Last 7 Days Activity"
    override val topArtistsTitle = "Top Artists"
    override val favoriteTracksTitle = "Top Tracks"
    override val playsSuffixFn: (Int) -> String = { "$it plays" }
    override val minutesShortFn: (Int) -> String = { "$it min" }

    override val settingsTitle = "Settings"
    override val languageCardTitle = "App Language / Dil"
    override val languageCardSubtitle = "Switch the interface language instantly"
    override val languageSystem = "System"
    override val languageTurkish = "Türkçe"
    override val languageEnglish = "English"
    override val engineCardTitle = "Streaming & Download Engine"
    override val engineCardSummary = "NewPipe Extractor + Media3 OkHttp • Direct M4A / Opus (Lightweight Engine)"
    override val ytAccountTitle = "YouTube Account"
    override val ytStatusConnected = "Status: Connected"
    override val ytStatusOptional = "Status: Not connected (Optional)"
    override val ytAccountDesc = "Sign in when YouTube asks for bot verification or age checks. Cookies are stored strictly on-device."
    override val ytRefreshSession = "Refresh Session"
    override val ytSignInBtn = "Sign in with YouTube"
    override val ytImportCookiesBtn = "Import cookies.txt"
    override val ytSignOutBtn = "Sign Out"
    override val ytSignInTitle = "Sign in to YouTube"
    override val ytCookiesHintMissing = "No YouTube session detected yet. Complete sign-in on the page first."
    override val ytCookiesImportedMsg = "Imported YouTube cookies.txt."
    override val ytCookiesInvalidMsg = "Selected file is not a valid Netscape cookies.txt."
    override val ytSignedOutMsg = "YouTube session cleared."
    override val ytSavedMsg = "YouTube session saved."
    override val defaultFormatTitle = "Default Download Format"
    override val defaultFormatSubtitle = "Used for quick downloads and batch playlists"
    override val storageLibraryTitle = "Storage, Cache & Local Library"
    override val saveFolderTitle = "Save Folder: Music/WaveDroid/"
    override val saveFolderDesc = "Downloaded tracks are saved inside your public Music directory."
    override val scanLocalMusicBtn = "Scan Device Local Music"
    override val scanningBtn = "Scanning..."
    override val folderFilterBtn = "Folder Filter (Excluded)"
    override val folderFilterExcludedFn: (Int) -> String = { "Folder Filter ($it excluded)" }
    override val folderFilterDialogTitle = "Excluded Audio Folders"
    override val folderFilterDialogEmpty = "No other audio folders found on device."
    override val noAudioPermMsg = "Audio storage permission is required to scan local music."
    override val cacheSectionTitle = "Smart Stream Cache"
    override val cacheUsedFn: (String, Int) -> String = { used, limit -> "Used: $used / Limit: $limit MB (limit applies on next launch)" }
    override val clearCacheBtn = "Clear Cache"
    override val cacheClearedMsgFn: (String) -> String = { "Cleared $it of cached audio" }
    override val appearanceCardTitle = "Player & Appearance"
    override val themeModeLabel = "Theme Mode"
    override val themeColorLabel = "Theme Accent Color"
    override val customColorToggle = "Customize Color"
    override val hexColorFieldLabel = "Hex Color Code (#RRGGBB)"
    override val applyHexBtn = "Apply"
    override val invalidHexMsg = "Invalid HEX color code. Example: #1E88E5"
    override val resetRedBtn = "Default Red"
    override val hueLabel = "Hue"
    override val saturationLabel = "Saturation"
    override val lightnessLabel = "Lightness"
    override val amoledTitle = "AMOLED Pure Black"
    override val amoledDesc = "True black background in dark mode for OLED screens"
    override val dynamicColorTitle = "Material You Dynamic Color"
    override val dynamicColorDesc = "Use Android 12+ wallpaper colors instead of custom accent"
    override val adaptivePlayerTitle = "Adaptive Player Colors"
    override val adaptivePlayerDesc = "Tint full-screen player background from current album artwork"
    override val crossfadeLabel = "Crossfade"
    override val secondsShortFn: (Int) -> String = { "$it s" }
    override val autoQueueTitle = "Smart Radio / Auto Queue"
    override val autoQueueDesc = "Continue with similar tracks when the queue ends"
    override val backupStatsTitle = "Backup & Statistics"
    override val exportPlaylistsBtn = "Export Playlists as JSON Backup"
    override val listeningStatsBtn = "Listening Summary (Stats)"
    override val updatesCardTitle = "Updates & About"
    override val currentVersionFn: (String) -> String = { "Current version: v$it • Open Source (GPL-3.0)" }
    override val checkForUpdatesBtn = "Check for Updates"
    override val checkingUpdatesBtn = "Checking..."
    override val updateAvailableTitleFn: (String) -> String = { "Update Available: v$it" }
    override val updateUpToDateMsg = "WaveDroid is up to date!"
    override val updateDownloadApkBtn = "Download APK"
    override val updateReleasePageBtn = "GitHub Release"
    override val updateFailedMsg = "Failed to check for updates"
    override val footerNotice = "WaveDroid v%s • 100% Open Source (GPL-3.0)"
}

object AppLocalization {
    fun resolveIsEnglish(
        appLanguage: AppLanguage,
        systemLanguage: String = Locale.getDefault().language
    ): Boolean = when (appLanguage) {
        AppLanguage.EN -> true
        AppLanguage.TR -> false
        AppLanguage.SYSTEM -> !systemLanguage.equals("tr", ignoreCase = true)
    }

    fun stringsFor(
        appLanguage: AppLanguage,
        systemLanguage: String = Locale.getDefault().language
    ): AppStrings = if (resolveIsEnglish(appLanguage, systemLanguage)) EnglishStrings else TurkishStrings
}

val LocalStrings = staticCompositionLocalOf<AppStrings> { TurkishStrings }
