package com.example.vegasniggasmapasskibidistoiletas;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MyWeather extends AppCompatActivity {
    private static final String MY_API = "a9a4bf0856acb84b9fabc9bb8d1362a4";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_weather);

        double lat = getIntent().getDoubleExtra("lat", 54.35);
        double lon = getIntent().getDoubleExtra("lon", 18.65);
        String url = "https://api.openweathermap.org/data/2.5/weather?lat=" + lat
                + "&lon=" + lon + "&units=metric&appid=" + MY_API;

        new Thread(() -> {
            String response = HttpRequest.excuteGet(url);
            runOnUiThread(() -> show(response));
        }).start();
    }

    private void show(String response) {
        if (response == null) {
            set(R.id.city, "Błąd pobierania (sprawdź internet i klucz API)");
            return;
        }
        try {
            JSONObject json = new JSONObject(response);
            JSONObject main = json.getJSONObject("main");
            JSONObject sys = json.getJSONObject("sys");

            set(R.id.city, json.getString("name") + ", " + sys.optString("country"));
            set(R.id.updated, "Updated at: " + format("dd/MM/yyyy HH:mm", json.getLong("dt")));
            set(R.id.description, json.getJSONArray("weather").getJSONObject(0)
                    .getString("description").toUpperCase(Locale.ROOT));
            set(R.id.temp, main.getDouble("temp") + "°C");
            set(R.id.minmax, "Min Temp: " + main.getDouble("temp_min") + "°C   |   Max Temp: "
                    + main.getDouble("temp_max") + "°C");
            set(R.id.sunrise, "Sunrise\n" + format("HH:mm", sys.getLong("sunrise")));
            set(R.id.sunset, "Sunset\n" + format("HH:mm", sys.getLong("sunset")));
            set(R.id.wind, "Wind\n" + json.getJSONObject("wind").getDouble("speed"));
            set(R.id.pressure, "Pressure\n" + main.getDouble("pressure"));
            set(R.id.humidity, "Humidity\n" + main.getInt("humidity"));
        } catch (JSONException e) {
            set(R.id.city, "Błąd odczytu danych");
        }
    }

    private String format(String pattern, long seconds) {
        return new SimpleDateFormat(pattern, Locale.getDefault()).format(new Date(seconds * 1000));
    }

    private void set(int id, String text) {
        ((TextView) findViewById(id)).setText(text);
    }
}