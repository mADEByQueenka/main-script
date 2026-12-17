package site.inforest.music;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.util.LruCache;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MainActivity extends AppCompatActivity {
    private static final String BASE = "https://music.inforest.site";
    private static final int BG = Color.rgb(8, 14, 25);
    private static final int PANEL = Color.rgb(18, 30, 50);
    private static final int BLUE = Color.rgb(142, 216, 255);
    private static final int MUTED = Color.rgb(151, 169, 193);
    private int currentAccent = BLUE;
    private LinearLayout rootLayout, miniPlayer;
    private final LruCache<String, Bitmap> imageCache = new LruCache<String, Bitmap>(Math.max(2048, (int)(Runtime.getRuntime().maxMemory()/1024/16))) {
        @Override protected int sizeOf(String key, Bitmap value) { return Math.max(1, value.getByteCount()/1024); }
    };

    private final ExecutorService io = Executors.newFixedThreadPool(4);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private ExoPlayer player;
    private LinearLayout content;
    private TextView pageTitle, playerTitle, playerArtist, playPause, status;
    private ImageView playerCover;
    private SeekBar seek;
    private EditText search;
    private ScrollView scroll;
    private JSONArray tracks = new JSONArray(), albums = new JSONArray(), artists = new JSONArray();
    private JSONArray queue = new JSONArray();
    private int queueIndex = -1;
    private JSONObject currentTrack;
    private final Set<String> favorites = new HashSet<>();
    private final List<LyricLine> lyricLines = new ArrayList<>();
    private final List<TextView> lyricViews = new ArrayList<>();
    private int activeLyric = -1;
    private String currentTab = "home";
    private Runnable searchTask;
    private boolean seeking = false;
    private String authToken = "";
    private String accountName = "";
    private String accountEmail = "";

    private static final class LyricLine {
        final long atMs;
        final String text;
        LyricLine(long atMs, String text) { this.atMs = atMs; this.text = text; }
    }

    @Override public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        prefs = getSharedPreferences("inforest_music", MODE_PRIVATE);
        favorites.addAll(prefs.getStringSet("favorites", Collections.emptySet()));
        authToken = prefs.getString("auth_token", "");
        player = new ExoPlayer.Builder(this).build();
        player.addListener(new Player.Listener() {
            @Override public void onIsPlayingChanged(boolean isPlaying) {
                if (playPause != null) playPause.setText(isPlaying ? "Ⅱ" : "▶");
            }
            @Override public void onPlaybackStateChanged(int state) { updateTimeline(); }
        });
        buildLayout();
        restoreCachedCatalog();
        loadCatalog();
        loadAccount();
        checkForUpdate();
        handler.post(tick);
    }

    private void buildLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        rootLayout = root;
        root.setPadding(dp(17), dp(14), dp(17), dp(9));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);
        ImageView logoMark = new ImageView(this);
        logoMark.setImageResource(R.drawable.ic_music);
        logoMark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        header.addView(logoMark, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout wordmark = new LinearLayout(this);
        wordmark.setOrientation(LinearLayout.VERTICAL);
        wordmark.setPadding(dp(10), 0, 0, 0);
        TextView logo = text("INFOREST", 12, Color.WHITE, true);
        logo.setLetterSpacing(0.14f);
        TextView logoSub = text("MUSIC", 8, BLUE, true);
        logoSub.setLetterSpacing(0.22f);
        wordmark.addView(logo);
        wordmark.addView(logoSub);
        header.addView(wordmark, new LinearLayout.LayoutParams(0, dp(40), 1));
        status = text("Подключаемся…", 11, MUTED, false);
        header.addView(status);
        root.addView(header);

        pageTitle = text("Слушать", 30, Color.WHITE, true);
        pageTitle.setPadding(0, dp(14), 0, dp(12));
        root.addView(pageTitle);

        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(MUTED);
        search.setHint("Трек, артист или альбом");
        search.setTextSize(14);
        search.setPadding(dp(14), 0, dp(14), 0);
        search.setBackground(roundGradient(Color.rgb(20, 33, 54), Color.rgb(13, 23, 40), 14));
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        root.addView(search, new LinearLayout.LayoutParams(-1, dp(46)));
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (searchTask != null) handler.removeCallbacks(searchTask);
                final String q = s.toString().trim();
                if (q.length() < 2) return;
                searchTask = () -> runSearch(q);
                handler.postDelayed(searchTask, 350);
            }
            @Override public void afterTextChanged(android.text.Editable e) {}
        });

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(14), 0, dp(18));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout mini = new LinearLayout(this);
        miniPlayer = mini;
        mini.setGravity(Gravity.CENTER_VERTICAL);
        mini.setPadding(dp(10), dp(8), dp(10), dp(8));
        mini.setBackground(roundGradient(Color.rgb(25, 43, 68), Color.rgb(14, 24, 42), 18));
        playerCover = new ImageView(this);
        playerCover.setImageResource(R.drawable.ic_music);
        mini.addView(playerCover, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        meta.setPadding(dp(10), 0, dp(6), 0);
        playerTitle = text("INFOREST Music", 13, Color.WHITE, true);
        playerArtist = text("Выбери композицию", 11, MUTED, false);
        meta.addView(playerTitle);
        meta.addView(playerArtist);
        mini.addView(meta, new LinearLayout.LayoutParams(0, -2, 1));
        Button prev = button("⏮");
        Button next = button("⏭");
        playPause = text("▶", 20, Color.WHITE, true);
        playPause.setGravity(Gravity.CENTER);
        prev.setOnClickListener(v -> playIndex(queueIndex - 1));
        next.setOnClickListener(v -> playIndex(queueIndex + 1));
        playPause.setOnClickListener(v -> togglePlayback());
        mini.addView(prev, new LinearLayout.LayoutParams(dp(38), dp(42)));
        mini.addView(playPause, new LinearLayout.LayoutParams(dp(38), dp(42)));
        mini.addView(next, new LinearLayout.LayoutParams(dp(38), dp(42)));
        root.addView(mini);

        seek = new SeekBar(this);
        seek.setMax(1000);
        seek.setProgressTintList(android.content.res.ColorStateList.valueOf(BLUE));
        seek.setThumbTintList(android.content.res.ColorStateList.valueOf(BLUE));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (fromUser && player.getDuration() > 0) seeking = true;
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { seeking = true; }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                if (player.getDuration() > 0) player.seekTo(player.getDuration() * bar.getProgress() / 1000L);
                seeking = false;
            }
        });
        root.addView(seek, new LinearLayout.LayoutParams(-1, dp(25)));

        LinearLayout nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER);
        String[] tabs = {"Слушать", "Поиск", "Моя музыка", "Профиль"};
        String[] ids = {"home", "search", "library", "profile"};
        for (int i = 0; i < tabs.length; i++) {
            final String id = ids[i];
            Button b = button(tabs[i]);
            b.setOnClickListener(v -> showTab(id));
            nav.addView(b, new LinearLayout.LayoutParams(0, dp(42), 1));
        }
        root.addView(nav);
        setContentView(root);
    }

    private void restoreCachedCatalog() {
        String cached = prefs.getString("catalog", null);
        if (cached == null) return;
        try {
            JSONObject data = new JSONObject(cached);
            tracks = data.optJSONArray("tracks") == null ? new JSONArray() : data.optJSONArray("tracks");
            albums = data.optJSONArray("albums") == null ? new JSONArray() : data.optJSONArray("albums");
            artists = data.optJSONArray("artists") == null ? new JSONArray() : data.optJSONArray("artists");
            renderHome();
        } catch (Exception ignored) {}
    }

    private void loadCatalog() {
        io.execute(() -> {
            try {
                JSONObject data = getJson("/v1/catalog/home");
                JSONArray newTracks = data.optJSONArray("tracks");
                JSONArray newAlbums = data.optJSONArray("albums");
                JSONArray newArtists = data.optJSONArray("artists");
                runOnUiThread(() -> {
                    tracks = newTracks == null ? new JSONArray() : newTracks;
                    albums = newAlbums == null ? new JSONArray() : newAlbums;
                    artists = newArtists == null ? new JSONArray() : newArtists;
                    prefs.edit().putString("catalog", data.toString()).apply();
                    status.setText("Подключено");
                    status.setTextColor(Color.rgb(112, 220, 167));
                    if ("home".equals(currentTab)) renderHome();
                });
            } catch (Exception e) {
                runOnUiThread(() -> status.setText("Нет соединения"));
            }
        });
    }

    private void renderHome() {
        content.removeAllViews();
        LinearLayout hero = panel();
        hero.setBackground(roundGradient(Color.rgb(27, 54, 91), Color.rgb(17, 26, 54), 23));
        ImageView heroMark = new ImageView(this);
        heroMark.setImageResource(R.drawable.ic_music);
        heroMark.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(heroMark, new LinearLayout.LayoutParams(dp(58), dp(58)));
        JSONObject firstTrack = tracks.optJSONObject(0);
        String heroCover = coverUrl(firstTrack, false);
        if (!heroCover.isEmpty()) loadImage(heroCover, heroMark, true);
        TextView eyebrow = text("INFOREST ORIGINAL · НОВЫЕ ОТКРЫТИЯ", 9, BLUE, true);
        TextView heading = text("Твоя музыка.\\nТвоё пространство.", 29, Color.WHITE, true);
        TextView copy = text("Открывай новые имена, находи любимые альбомы и слушай независимую музыку в одном месте.", 13, MUTED, false);
        Button listen = button("▶  Слушать новинки");
        listen.setOnClickListener(v -> { if (tracks.length() > 0) playTrackAt(0, tracks); });
        hero.addView(eyebrow);
        hero.addView(heading, marginTop(8));
        hero.addView(copy, marginTop(8));
        hero.addView(listen, marginTop(12));
        content.addView(hero);

        addSectionTitle("Новые релизы", "Свежие треки из каталога INFOREST");
        addTracks(tracks);
        if (albums.length() > 0) {
            addSectionTitle("Альбомы", "Релизы независимых артистов");
            addCards(albums, true);
        }
        if (artists.length() > 0) {
            addSectionTitle("Артисты", "Открывай новых авторов");
            addCards(artists, false);
        }
    }

    private void addSectionTitle(String title, String subtitle) {
        TextView h = text(title, 20, Color.WHITE, true);
        content.addView(h, marginTop(22));
        TextView sub = text(subtitle, 11, MUTED, false);
        content.addView(sub, marginTop(3));
    }

    private void addTracks(JSONArray list) {
        if (list == null || list.length() == 0) {
            content.addView(empty("В каталоге пока нет опубликованных композиций."), marginTop(8));
            return;
        }
        LinearLayout box = panel();
        for (int i = 0; i < list.length(); i++) {
            JSONObject track = list.optJSONObject(i);
            if (track != null) box.addView(trackRow(track, list, i));
        }
        content.addView(box, marginTop(9));
    }

    private View trackRow(JSONObject track, JSONArray list, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(5), dp(8), dp(5), dp(8));
        ImageView cover = new ImageView(this);
        cover.setImageResource(R.drawable.ic_music);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        row.addView(cover, new LinearLayout.LayoutParams(dp(48), dp(48)));
        String imageUrl = coverUrl(track, false);
        if (!imageUrl.isEmpty()) loadImage(imageUrl, cover);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(10), 0, dp(5), 0);
        TextView title = text(track.optString("title", "Без названия"), 13, Color.WHITE, true);
        TextView artist = text(track.optString("artist_name", "Артист"), 11, MUTED, false);
        info.addView(title);
        info.addView(artist, marginTop(4));
        row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        Button favorite = button(favorites.contains(track.optString("id")) ? "♥" : "♡");
        favorite.setTextColor(favorites.contains(track.optString("id")) ? Color.rgb(255,132,165) : Color.rgb(180,204,231));
        favorite.setOnClickListener(v -> toggleFavorite(track.optString("id")));
        row.addView(favorite, new LinearLayout.LayoutParams(dp(38), dp(42)));
        Button play = button("▶");
        play.setOnClickListener(v -> playTrackAt(index, list));
        row.addView(play, new LinearLayout.LayoutParams(dp(42), dp(42)));
        return row;
    }

    private void addCards(JSONArray list, boolean isAlbum) {
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.optJSONObject(i);
            if (item == null) continue;
            LinearLayout card = panel();
            ImageView image = new ImageView(this);
            image.setImageResource(R.drawable.ic_music);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(image, new LinearLayout.LayoutParams(dp(110), dp(110)));
            String imagePath = coverUrl(item, isAlbum);
            if (!imagePath.isEmpty()) loadImage(imagePath, image);
            TextView title = text(isAlbum ? item.optString("title") : item.optString("artist_name"), 13, Color.WHITE, true);
            TextView subtitle = text(isAlbum ? item.optString("artist_name") : "Артист INFOREST", 11, MUTED, false);
            card.addView(title, marginTop(8));
            card.addView(subtitle, marginTop(3));
            content.addView(card, marginTop(8));
        }
    }

    private void runSearch(String query) {
        io.execute(() -> {
            try {
                JSONObject result = getJson("/v1/search?q=" + enc(query));
                JSONArray found = result.optJSONArray("tracks");
                runOnUiThread(() -> {
                    currentTab = "search";
                    pageTitle.setText("Результаты поиска");
                    content.removeAllViews();
                    content.addView(text("«" + query + "»", 20, Color.WHITE, true));
                    addTracks(found == null ? new JSONArray() : found);
                });
            } catch (Exception e) {
                runOnUiThread(() -> toast(e.getMessage()));
            }
        });
    }

    private void showTab(String tab) {
        currentTab = tab;
        if ("home".equals(tab)) { pageTitle.setText("Слушать"); renderHome(); return; }
        if ("search".equals(tab)) { pageTitle.setText("Поиск"); content.removeAllViews(); content.addView(empty("Введи название композиции или артиста в строке поиска.")); return; }
        if ("profile".equals(tab)) { renderProfile(); return; }
        pageTitle.setText("Моя музыка");
        content.removeAllViews();
        if (authToken.isEmpty()) {
            content.addView(empty("Войди в аккаунт, чтобы видеть избранное на всех устройствах."), marginTop(8));
            Button login = button("Войти");
            login.setOnClickListener(v -> showAuthDialog(false));
            content.addView(login, marginTop(12));
            Button register = button("Создать аккаунт");
            register.setOnClickListener(v -> showAuthDialog(true));
            content.addView(register, marginTop(8));
            return;
        }
        JSONArray saved = new JSONArray();
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject t = tracks.optJSONObject(i);
            if (t != null && favorites.contains(t.optString("id"))) saved.put(t);
        }
        addSectionTitle("Избранное", saved.length() + " треков");
        addTracks(saved);
    }

    private void playTrackAt(int index, JSONArray list) {
        if (list == null || index < 0 || index >= list.length()) return;
        queue = list;
        queueIndex = index;
        currentTrack = list.optJSONObject(index);
        if (currentTrack == null) return;
        String id = currentTrack.optString("id");
        String title = currentTrack.optString("title", "Без названия");
        String artist = currentTrack.optString("artist_name", "Артист");
        playerTitle.setText(title);
        playerArtist.setText(artist);
        String cover = coverUrl(currentTrack, false);
        if (!cover.isEmpty()) loadImage(cover, playerCover, true);
        else { playerCover.setImageResource(R.drawable.ic_music); applyArtworkTheme(null); }
        player.setMediaItem(MediaItem.fromUri(BASE + "/v1/tracks/" + Uri.encode(id) + "/stream"));
        player.prepare();
        player.play();
        loadLyrics(currentTrack);
    }

    private void playIndex(int index) {
        if (queue.length() == 0) return;
        int n = (index + queue.length()) % queue.length();
        playTrackAt(n, queue);
    }

    private void togglePlayback() {
        if (player.isPlaying()) player.pause();
        else if (player.getMediaItemCount() > 0) player.play();
    }

    private void prefetchLyrics() {
        for (int i = 0; i < Math.min(tracks.length(), 24); i++) {
            JSONObject track = tracks.optJSONObject(i);
            if (track == null) continue;
            final String id = track.optString("id");
            if (prefs.contains("lyrics_" + id)) continue;
            final String title = track.optString("title"), artist = track.optString("artist_name");
            io.execute(() -> {
                try {
                    String path = "/v1/lyrics?trackId=" + enc(id) + "&title=" + enc(title) + "&artist=" + enc(artist);
                    JSONObject data = getJson(path);
                    if (data.has("syncedLyrics") || data.has("plainLyrics")) prefs.edit().putString("lyrics_" + id, data.toString()).apply();
                } catch (Exception ignored) {}
            });
        }
    }

    private void loadLyrics(JSONObject track) {
        if (track == null) return;
        String id = track.optString("id");
        String cached = prefs.getString("lyrics_" + id, null);
        if (cached != null) {
            try { renderLyrics(new JSONObject(cached), track); } catch (Exception ignored) {}
        } else {
            renderLyrics(new JSONObject(), track);
        }
        io.execute(() -> {
            try {
                String path = "/v1/lyrics?trackId=" + enc(id) + "&title=" + enc(track.optString("title")) + "&artist=" + enc(track.optString("artist_name"));
                JSONObject data = getJson(path);
                prefs.edit().putString("lyrics_" + id, data.toString()).apply();
                runOnUiThread(() -> {
                    if (currentTrack != null && id.equals(currentTrack.optString("id"))) renderLyrics(data, track);
                });
            } catch (Exception ignored) {}
        });
    }

    private void renderLyrics(JSONObject data, JSONObject track) {
        lyricLines.clear();
        lyricViews.clear();
        content.removeAllViews();
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("Текст песни", 22, Color.WHITE, true);
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Button close = button("Закрыть");
        close.setOnClickListener(v -> { if (currentTab.equals("home")) renderHome(); else showTab(currentTab); });
        heading.addView(close);
        content.addView(heading);
        content.addView(text(track.optString("title") + " — " + track.optString("artist_name"), 12, MUTED, false), marginTop(7));

        String synced = data.optString("syncedLyrics", "");
        Matcher matcher = Pattern.compile("\\\\[(\\\\d{1,2}):(\\\\d{2})(?:[.:](\\\\d{1,3}))?\\\\]\\\\s*(.+)").matcher(synced);
        while (matcher.find()) {
            long fraction = 0;
            try { fraction = Long.parseLong((matcher.group(3) == null ? "0" : (matcher.group(3) + "00").substring(0, 3))); } catch (Exception ignored) {}
            long time = (Long.parseLong(matcher.group(1)) * 60 + Long.parseLong(matcher.group(2))) * 1000 + fraction;
            lyricLines.add(new LyricLine(time, matcher.group(4)));
        }
        if (!lyricLines.isEmpty()) {
            for (LyricLine line : lyricLines) {
                TextView view = text(line.text, 20, MUTED, true);
                view.setPadding(0, dp(11), 0, dp(11));
                content.addView(view);
                lyricViews.add(view);
            }
        } else {
            String plain = data.optString("plainLyrics", "");
            content.addView(text(plain.isEmpty() ? "Текст для этой композиции пока не найден. Доступные тексты будут сохранены автоматически." : plain, 15, Color.WHITE, false), marginTop(18));
        }
    }

    private void syncLyrics() {
        if (lyricLines.isEmpty() || player.getCurrentPosition() < 0) return;
        long pos = player.getCurrentPosition();
        int active = -1;
        for (int i = 0; i < lyricLines.size(); i++) {
            if (pos >= lyricLines.get(i).atMs) active = i; else break;
        }
        if (active == activeLyric) return;
        activeLyric = active;
        for (int i = 0; i < lyricViews.size(); i++) {
            lyricViews.get(i).setTextColor(i == active ? Color.WHITE : MUTED);
            lyricViews.get(i).setAlpha(i == active ? 1f : .52f);
        }
    }

    private void updateTimeline() {
        if (seek == null || seeking) return;
        long duration = player.getDuration(), position = player.getCurrentPosition();
        if (duration > 0) seek.setProgress((int) Math.min(1000, position * 1000 / duration));
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            syncLyrics();
            updateTimeline();
            handler.postDelayed(this, 350);
        }
    };

    private JSONObject getJson(String path) throws Exception { return requestJson(path, "GET", null); }

    private JSONObject requestJson(String path, String method, JSONObject payload) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setRequestProperty("Accept", "application/json");
        if (!authToken.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + authToken);
        if (payload != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (java.io.OutputStream out = c.getOutputStream()) { out.write(payload.toString().getBytes(StandardCharsets.UTF_8)); }
        }
        int status = c.getResponseCode();
        InputStream stream = status >= 400 ? c.getErrorStream() : c.getInputStream();
        try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (in != null) { byte[] buf = new byte[8192]; int n; while ((n = in.read(buf)) > 0) out.write(buf, 0, n); }
            String raw = new String(out.toByteArray(), StandardCharsets.UTF_8);
            JSONObject result = new JSONObject(raw.isEmpty() ? "{}" : raw);
            if (status >= 400) throw new Exception(result.optString("error", "Ошибка сервера " + status));
            return result;
        } finally { c.disconnect(); }
    }

    private void loadAccount() {
        if (authToken.isEmpty()) return;
        io.execute(() -> {
            try {
                JSONObject me = getJson("/v1/me").optJSONObject("user");
                if (me == null) throw new Exception("Сессия завершена");
                JSONArray saved = getJson("/v1/favorites").optJSONArray("tracks");
                Set<String> ids = new HashSet<>();
                if (saved != null) for (int i = 0; i < saved.length(); i++) {
                    JSONObject t = saved.optJSONObject(i); if (t != null) ids.add(t.optString("id"));
                }
                accountName = me.optString("display_name", "Слушатель");
                accountEmail = me.optString("email", "");
                favorites.clear(); favorites.addAll(ids);
                prefs.edit().putStringSet("favorites", new HashSet<>(favorites)).apply();
                runOnUiThread(() -> { if ("library".equals(currentTab)) showTab("library"); });
            } catch (Exception e) {
                authToken = "";
                prefs.edit().remove("auth_token").apply();
                accountName = ""; accountEmail = "";
                runOnUiThread(() -> { if ("library".equals(currentTab)) showTab("library"); });
            }
        });
    }

    private void toggleFavorite(String id) {
        if (id == null || id.isEmpty()) return;
        if (authToken.isEmpty()) { showAuthDialog(false); return; }
        final boolean remove = favorites.contains(id);
        io.execute(() -> {
            try {
                requestJson("/v1/favorites/" + Uri.encode(id), remove ? "DELETE" : "POST", new JSONObject());
                if (remove) favorites.remove(id); else favorites.add(id);
                prefs.edit().putStringSet("favorites", new HashSet<>(favorites)).apply();
                runOnUiThread(() -> {
                    toast(remove ? "Удалено из избранного" : "Добавлено в избранное");
                    if ("library".equals(currentTab)) showTab("library");
                });
            } catch (Exception e) { runOnUiThread(() -> toast(e.getMessage())); }
        });
    }

    private void renderProfile() {
        pageTitle.setText("Профиль");
        content.removeAllViews();
        LinearLayout profile = panel();
        TextView avatar = text(accountName.isEmpty() ? "◉" : accountName.substring(0,1).toUpperCase(), 34, BLUE, true);
        avatar.setGravity(Gravity.CENTER);
        profile.addView(avatar, new LinearLayout.LayoutParams(-1, dp(70)));
        profile.addView(text(accountName.isEmpty() ? "Твоя музыкальная страница" : accountName, 22, Color.WHITE, true), marginTop(10));
        profile.addView(text(accountEmail.isEmpty() ? "Войди, чтобы синхронизировать библиотеку." : accountEmail, 12, MUTED, false), marginTop(5));
        content.addView(profile);
        if (authToken.isEmpty()) {
            Button login = button("Войти");
            login.setOnClickListener(v -> showAuthDialog(false));
            content.addView(login, marginTop(14));
            Button register = button("Создать аккаунт");
            register.setOnClickListener(v -> showAuthDialog(true));
            content.addView(register, marginTop(8));
            return;
        }
        Button action = button("Выйти из аккаунта");
        action.setOnClickListener(v -> {
            if (authToken.isEmpty()) showAuthDialog(false);
            else new AlertDialog.Builder(this).setTitle("Выйти из INFOREST Music?").setNegativeButton("Отмена", null).setPositiveButton("Выйти", (d,w) -> {
                io.execute(() -> {
                    try { requestJson("/v1/auth/logout", "POST", new JSONObject()); } catch (Exception ignored) {}
                    authToken=""; accountName=""; accountEmail=""; favorites.clear();
                    prefs.edit().remove("auth_token").remove("favorites").apply();
                    runOnUiThread(() -> { toast("Ты вышла из аккаунта"); showTab("profile"); });
                });
            }).show();
        });
        content.addView(action, marginTop(14));
    }

    private void showAuthDialog(boolean register) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(4));
        EditText email = new EditText(this); email.setSingleLine(true); email.setHint("Email"); email.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText password = new EditText(this); password.setSingleLine(true); password.setHint("Пароль (минимум 10 символов)"); password.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText display = new EditText(this); display.setSingleLine(true); display.setHint("Имя в профиле");
        android.widget.CheckBox terms = new android.widget.CheckBox(this); terms.setText("Принимаю условия использования");
        android.widget.CheckBox privacy = new android.widget.CheckBox(this); privacy.setText("Ознакомилась с политикой конфиденциальности");
        form.addView(email); form.addView(password);
        if (register) { form.addView(display); form.addView(terms); form.addView(privacy); }
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(register ? "Создать аккаунт" : "Войти в INFOREST")
            .setView(form).setNegativeButton("Отмена", null)
            .setPositiveButton(register ? "Зарегистрироваться" : "Войти", null).create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String mail=email.getText().toString().trim(), pass=password.getText().toString();
            if (mail.isEmpty() || pass.length()<10 || (register && (display.getText().toString().trim().isEmpty() || !terms.isChecked() || !privacy.isChecked()))) { toast("Заполни поля и отметь согласия для регистрации."); return; }
            JSONObject body=new JSONObject();
            try { body.put("email",mail); body.put("password",pass); if(register){body.put("display_name",display.getText().toString().trim());body.put("termsAccepted",true);body.put("privacyAccepted",true);} } catch(Exception ignored){}
            io.execute(() -> {
                try {
                    JSONObject result=requestJson(register?"/v1/auth/register":"/v1/auth/login","POST",body);
                    authToken=result.optString("token",""); JSONObject user=result.optJSONObject("user");
                    if(authToken.isEmpty()||user==null)throw new Exception("Сервер не вернул данные аккаунта");
                    accountName=user.optString("display_name","Слушатель");accountEmail=user.optString("email",mail);
                    prefs.edit().putString("auth_token",authToken).apply();
                    loadAccount();
                    runOnUiThread(() -> {dialog.dismiss();toast(register?"Аккаунт создан":"Вход выполнен");showTab("profile");});
                } catch(Exception e){runOnUiThread(() -> toast(e.getMessage()));}
            });
        }));
        dialog.show();
    }

    private String coverUrl(JSONObject item, boolean album) {
        if (item == null) return "";
        String direct = item.optString("cover_url", "");
        if (!direct.isEmpty()) return direct.startsWith("http") ? direct : BASE + direct;
        String id = item.optString("id", "");
        if (!item.optString("cover_key", "").isEmpty() && !id.isEmpty())
            return BASE + (album ? "/v1/albums/" : "/v1/tracks/") + Uri.encode(id) + "/cover";
        String albumId = item.optString("album_id", "");
        if (!album && !albumId.isEmpty() && !item.optString("album_cover_key", "").isEmpty())
            return BASE + "/v1/albums/" + Uri.encode(albumId) + "/cover";
        return "";
    }

    private void loadImage(String url, ImageView view) { loadImage(url, view, false); }

    private void loadImage(String url, ImageView view, boolean updateTheme) {
        if (url == null || url.isEmpty() || view == null) return;
        view.setTag(url);
        Bitmap cached = imageCache.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            if (updateTheme) applyArtworkTheme(cached);
            return;
        }
        io.execute(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(7000); c.setReadTimeout(9000); c.setUseCaches(true);
                byte[] bytes;
                try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192]; int n;
                    while ((n = in.read(buffer)) > 0) { out.write(buffer, 0, n); if (out.size() > 5*1024*1024) break; }
                    bytes = out.toByteArray();
                }
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                int sample = 1;
                while (bounds.outWidth/sample > 512 || bounds.outHeight/sample > 512) sample *= 2;
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = sample;
                options.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
                if (bitmap != null) {
                    imageCache.put(url, bitmap);
                    runOnUiThread(() -> {
                        if (url.equals(view.getTag())) {
                            view.setImageBitmap(bitmap);
                            if (updateTheme) applyArtworkTheme(bitmap);
                        }
                    });
                }
            } catch (Exception ignored) {
            } finally { if (c != null) c.disconnect(); }
        });
    }

    private int blend(int base, int accent, float amount) {
        int r = Math.round(Color.red(base)*(1-amount)+Color.red(accent)*amount);
        int g = Math.round(Color.green(base)*(1-amount)+Color.green(accent)*amount);
        int b = Math.round(Color.blue(base)*(1-amount)+Color.blue(accent)*amount);
        return Color.rgb(r,g,b);
    }

    private void applyArtworkTheme(Bitmap bitmap) {
        int accent = BLUE;
        if (bitmap != null && !bitmap.isRecycled()) {
            float best = -1f;
            for (int y=0; y<bitmap.getHeight(); y+=Math.max(1,bitmap.getHeight()/20)) {
                for (int x=0; x<bitmap.getWidth(); x+=Math.max(1,bitmap.getWidth()/20)) {
                    int color = bitmap.getPixel(x,y);
                    int hi = Math.max(Color.red(color),Math.max(Color.green(color),Color.blue(color)));
                    int lo = Math.min(Color.red(color),Math.min(Color.green(color),Color.blue(color)));
                    float saturation = hi == 0 ? 0f : (hi-lo)/(float)hi;
                    float light = (Color.red(color)+Color.green(color)+Color.blue(color))/3f;
                    if (Color.alpha(color)<150 || saturation<.22f || light<36f || light>232f) continue;
                    float score = saturation*(1f-Math.abs(light-132f)/180f);
                    if (score>best) { best=score; accent=color; }
                }
            }
            float light=(Color.red(accent)+Color.green(accent)+Color.blue(accent))/3f;
            if(light<90f) accent=blend(accent,Color.WHITE,.22f);
            if(light>205f) accent=blend(accent,Color.BLACK,.16f);
        }
        currentAccent=accent;
        int finalAccent=accent;
        runOnUiThread(() -> {
            if(rootLayout!=null) rootLayout.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{blend(BG,finalAccent,.22f),BG}));
            if(miniPlayer!=null) miniPlayer.setBackground(roundGradient(blend(PANEL,finalAccent,.32f),blend(BG,finalAccent,.16f),18));
            if(seek!=null){
                seek.setProgressTintList(android.content.res.ColorStateList.valueOf(finalAccent));
                seek.setThumbTintList(android.content.res.ColorStateList.valueOf(finalAccent));
            }
            if(playPause!=null) playPause.setTextColor(finalAccent);
            getWindow().setStatusBarColor(blend(BG,finalAccent,.18f));
            getWindow().setNavigationBarColor(BG);
        });
    }

    private void checkForUpdate() {
        io.execute(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL("https://api.github.com/repos/mADEByQueenka/main-script/releases/latest").openConnection();
                c.setConnectTimeout(7000); c.setReadTimeout(7000); c.setRequestProperty("Accept", "application/vnd.github+json");
                JSONObject data;
                try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] b = new byte[4096]; int n; while ((n = in.read(b)) > 0) out.write(b, 0, n);
                    data = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
                }
                String tag = data.optString("tag_name", "");
                if (!tag.isEmpty() && tag.compareTo("v" + BuildConfig.VERSION_NAME) > 0) {
                    JSONArray assets = data.optJSONArray("assets");
                    String apk = null;
                    if (assets != null) for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a != null && a.optString("name").endsWith(".apk")) { apk = a.optString("browser_download_url"); break; }
                    }
                    if (apk != null) {
                        final String url = apk;
                        runOnUiThread(() -> new AlertDialog.Builder(this).setTitle("Доступно обновление")
                            .setMessage("Новая версия INFOREST Music " + tag + " уже опубликована.")
                            .setNegativeButton("Позже", null)
                            .setPositiveButton("Открыть загрузку", (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))))
                            .show());
                    }
                }
            } catch (Exception ignored) {
            } finally { if (c != null) c.disconnect(); }
        });
    }

    private void toast(String message) { Toast.makeText(this, message == null || message.isEmpty() ? "Не удалось выполнить действие" : message, Toast.LENGTH_SHORT).show(); }
    private String enc(String s) { try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return ""; } }
    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable round(int color, int radius) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); d.setStroke(dp(1), Color.argb(34,190,222,255)); return d; }
    private GradientDrawable roundGradient(int start, int end, int radius) { GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{start, end}); d.setCornerRadius(dp(radius)); d.setStroke(dp(1), Color.argb(42,190,222,255)); return d; }
    private LinearLayout panel() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(14),dp(14),dp(14),dp(14)); l.setBackground(roundGradient(Color.rgb(23,38,61),Color.rgb(14,24,41),20)); return l; }
    private TextView text(String value, int size, int color, boolean bold) { TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t; }
    private Button button(String value) { Button b = new Button(this); b.setText(value); b.setTextSize(12); b.setTextColor(BG); b.setTypeface(Typeface.DEFAULT,Typeface.BOLD); b.setAllCaps(false); int light=blend(currentAccent,Color.WHITE,.22f); b.setBackground(roundGradient(light,blend(light,BG,.18f),13)); return b; }
    private TextView empty(String value) { TextView t = text(value,13,MUTED,false); t.setGravity(Gravity.CENTER); t.setPadding(dp(16),dp(28),dp(16),dp(28)); t.setBackground(round(PANEL,16)); return t; }
    private LinearLayout.LayoutParams marginTop(int dp) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,-2); p.topMargin = dp(dp); return p; }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (player != null) { player.release(); player = null; }
        io.shutdownNow();
        super.onDestroy();
    }
}
