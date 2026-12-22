package com.makd.afinity.ui.tv.weather

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.makd.afinity.R
import com.makd.afinity.data.models.weather.WeatherCondition

@get:StringRes
internal val WeatherCondition.labelRes: Int
    get() =
        when (this) {
            WeatherCondition.CLEAR -> R.string.weather_clear
            WeatherCondition.MOSTLY_CLEAR -> R.string.weather_mostly_clear
            WeatherCondition.PARTLY_CLOUDY -> R.string.weather_partly_cloudy
            WeatherCondition.CLOUDY -> R.string.weather_cloudy
            WeatherCondition.FOG -> R.string.weather_fog
            WeatherCondition.FREEZING_FOG -> R.string.weather_freezing_fog
            WeatherCondition.DRIZZLE -> R.string.weather_drizzle
            WeatherCondition.FREEZING_DRIZZLE -> R.string.weather_freezing_drizzle
            WeatherCondition.LIGHT_RAIN -> R.string.weather_light_rain
            WeatherCondition.RAIN -> R.string.weather_rain
            WeatherCondition.HEAVY_RAIN -> R.string.weather_heavy_rain
            WeatherCondition.FREEZING_RAIN -> R.string.weather_freezing_rain
            WeatherCondition.LIGHT_SNOW -> R.string.weather_light_snow
            WeatherCondition.SNOW -> R.string.weather_snow
            WeatherCondition.HEAVY_SNOW -> R.string.weather_heavy_snow
            WeatherCondition.RAIN_SHOWERS -> R.string.weather_rain_showers
            WeatherCondition.SNOW_SHOWERS -> R.string.weather_snow_showers
            WeatherCondition.THUNDERSTORM -> R.string.weather_thunderstorm
            WeatherCondition.HEAVY_THUNDERSTORM -> R.string.weather_heavy_thunderstorm
            WeatherCondition.THUNDERSTORM_WITH_HAIL -> R.string.weather_thunderstorm_hail
        }

@DrawableRes
internal fun WeatherCondition.iconRes(isDay: Boolean): Int =
    when (this) {
        WeatherCondition.CLEAR ->
            if (isDay) R.drawable.ic_weather_clear_day else R.drawable.ic_weather_clear_night
        WeatherCondition.MOSTLY_CLEAR ->
            if (isDay) R.drawable.ic_weather_mostly_clear_day
            else R.drawable.ic_weather_mostly_clear_night
        WeatherCondition.PARTLY_CLOUDY ->
            if (isDay) R.drawable.ic_weather_partly_cloudy_day
            else R.drawable.ic_weather_partly_cloudy_night
        WeatherCondition.CLOUDY -> R.drawable.ic_weather_overcast
        WeatherCondition.FOG -> R.drawable.ic_weather_fog
        WeatherCondition.FREEZING_FOG -> R.drawable.ic_weather_overcast_fog
        WeatherCondition.DRIZZLE -> R.drawable.ic_weather_drizzle
        WeatherCondition.FREEZING_DRIZZLE -> R.drawable.ic_weather_sleet
        WeatherCondition.LIGHT_RAIN -> R.drawable.ic_weather_rain
        WeatherCondition.RAIN -> R.drawable.ic_weather_overcast_rain
        WeatherCondition.HEAVY_RAIN -> R.drawable.ic_weather_extreme_rain
        WeatherCondition.FREEZING_RAIN -> R.drawable.ic_weather_overcast_sleet
        WeatherCondition.LIGHT_SNOW -> R.drawable.ic_weather_snow
        WeatherCondition.SNOW -> R.drawable.ic_weather_overcast_snow
        WeatherCondition.HEAVY_SNOW -> R.drawable.ic_weather_extreme_snow
        WeatherCondition.RAIN_SHOWERS ->
            if (isDay) R.drawable.ic_weather_partly_cloudy_day_rain
            else R.drawable.ic_weather_partly_cloudy_night_rain
        WeatherCondition.SNOW_SHOWERS ->
            if (isDay) R.drawable.ic_weather_partly_cloudy_day_snow
            else R.drawable.ic_weather_partly_cloudy_night_snow
        WeatherCondition.THUNDERSTORM -> R.drawable.ic_weather_thunderstorms
        WeatherCondition.HEAVY_THUNDERSTORM -> R.drawable.ic_weather_thunderstorms_extreme
        WeatherCondition.THUNDERSTORM_WITH_HAIL -> R.drawable.ic_weather_thunderstorms_hail
    }
