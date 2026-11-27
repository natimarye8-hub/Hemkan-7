package com.hemkan7.movies;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    // 1. እዚህ ጋር የቦትህን Token አስገባ (ለምሳሌ: 123456789:ABCdefGHIjklMNOpqrsTUVwxyz)
    private static final String BOT_TOKEN = "8486206907:AAEjvhyXc8fDK0amrAy1Zbg7t7fMkiozJbw";
    
    // 2. እዚህ ጋር የቻናልህን Username ያለ @ አስገባ (ለምሳሌ: hemkan7movies)
    private static final String CHANNEL_USERNAME = "https://t.me/fxnux";

    private GridView gridMovies;
    private ProgressBar progressBar;
    private EditText etSearch;
    private TextView btnRefresh;

    private List<MovieItem> allMovies = new ArrayList<>();
    private List<MovieItem> filteredMovies = new ArrayList<>();
    private MovieAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        gridMovies = findViewById(R.id.gridMovies);
        progressBar = findViewById(R.id.progressBar);
        etSearch = findViewById(R.id.etSearch);
        btnRefresh = findViewById(R.id.btnRefresh);

        adapter = new MovieAdapter();
        gridMovies.setAdapter(adapter);

        // ፊልም ሲነካ ወደ ቴሌግራም መውሰድ
        gridMovies.setOnItemClickListener((parent, view, position, id) -> {
            MovieItem selected = filteredMovies.get(position);
            openTelegramLink(selected.telegramLink);
        });

        // ፍለጋ (Search)
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterMovies(s.toString());
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnRefresh.setOnClickListener(v -> new FetchTelegramPostsTask().execute());

        // አፑ ሲከፈት ፊልሞችን መጫን
        new FetchTelegramPostsTask().execute();
    }

    private void filterMovies(String query) {
        filteredMovies.clear();
        if (query.isEmpty()) {
            filteredMovies.addAll(allMovies);
        } else {
            for (MovieItem item : allMovies) {
                if (item.title.toLowerCase().contains(query.toLowerCase())) {
                    filteredMovies.add(item);
                }
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void openTelegramLink(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "እባክዎ መጀመሪያ Telegram አፕ ይጫኑ!", Toast.LENGTH_LONG).show();
        }
    }

    // ከቴሌግራም ቦት መረጃ የሚያመጣ ክፍል
    private class FetchTelegramPostsTask extends AsyncTask<Void, Void, List<MovieItem>> {

        @Override
        protected void onPreExecute() {
            progressBar.setVisibility(View.VISIBLE);
        }

        @Override
        protected List<MovieItem> doInBackground(Void... voids) {
            List<MovieItem> fetchedList = new ArrayList<>();
            try {
                String apiUrl = "https://telegram.org" + BOT_TOKEN + "/getUpdates";
                URL url = new URL(apiUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();

                JSONObject jsonResponse = new JSONObject(response.toString());
                if (jsonResponse.getBoolean("ok")) {
                    JSONArray updates = jsonResponse.getJSONArray("result");

                    for (int i = 0; i < updates.length(); i++) {
                        JSONObject update = updates.getJSONObject(i);
                        if (update.has("channel_post")) {
                            JSONObject post = update.getJSONObject("channel_post");
                            int messageId = post.getInt("message_id");
                            String postLink = "https://t.me" + CHANNEL_USERNAME + "/" + messageId;

                            String title = "HEMKAN 7 Movie #" + messageId;
                            if (post.has("caption")) {
                                title = post.getString("caption");
                            } else if (post.has("text")) {
                                title = post.getString("text");
                            }

                            String imageUrl = "";
                            if (post.has("photo")) {
                                JSONArray photos = post.getJSONArray("photo");
                                JSONObject bestPhoto = photos.getJSONObject(photos.length() - 1);
                                String fileId = bestPhoto.getString("file_id");
                                imageUrl = getTelegramFileUrl(fileId);
                            }

                            fetchedList.add(new MovieItem(title, imageUrl, postLink));
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            Collections.reverse(fetchedList); // አዲስ የተለጠፉት ከላይ እንዲሆኑ
            return fetchedList;
        }

        private String getTelegramFileUrl(String fileId) {
            try {
                String fileApi = "https://telegram.org" + BOT_TOKEN + "/getFile?file_id=" + fileId;
                URL url = new URL(fileApi);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONObject res = new JSONObject(sb.toString());
                if (res.getBoolean("ok")) {
                    String filePath = res.getJSONObject("result").getString("file_path");
                    return "https://telegram.org" + BOT_TOKEN + "/" + filePath;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            return "";
        }

        @Override
        protected void onPostExecute(List<MovieItem> result) {
            progressBar.setVisibility(View.GONE);
            if (!result.isEmpty()) {
                allMovies.clear();
                allMovies.addAll(result);
                filterMovies(etSearch.getText().toString());
            } else {
                Toast.makeText(MainActivity.this, "ምንም ፖስት አልተገኘም። ቻናሉ ላይ ፖስት ያድርጉ!", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ዝርዝሩን የሚያሳይ Adapter
    private class MovieAdapter extends BaseAdapter {
        @Override
        public int getCount() { return filteredMovies.size(); }

        @Override
        public Object getItem(int position) { return filteredMovies.get(position); }

        @Override
        public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(MainActivity.this).inflate(R.layout.item_movie, parent, false);
            }

            MovieItem item = filteredMovies.get(position);
            TextView tvTitle = convertView.findViewById(R.id.tvTitle);
            ImageView imgPoster = convertView.findViewById(R.id.imgPoster);

            tvTitle.setText(item.title);
            imgPoster.setImageResource(android.R.color.darker_gray);

            if (!item.imageUrl.isEmpty()) {
                new LoadImageTask(imgPoster).execute(item.imageUrl);
            }

            return convertView;
        }
    }

    // ፎቶዎችን ከኢንተርኔት የሚያወርድ ክፍል
    private static class LoadImageTask extends AsyncTask<String, Void, Bitmap> {
        private final ImageView imageView;

        public LoadImageTask(ImageView imageView) {
            this.imageView = imageView;
        }

        @Override
        protected Bitmap doInBackground(String... urls) {
            try {
                InputStream in = new URL(urls[0]).openStream();
                return BitmapFactory.decodeStream(in);
            } catch (Exception e) {
                return null;
            }
        }

        @Override
        protected void onPostExecute(Bitmap bitmap) {
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
            }
        }
    }
}
