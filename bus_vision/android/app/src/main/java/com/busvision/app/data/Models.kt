package com.busvision.app.data

// JSON field names are snake_case on the server; Gson converts them to camelCase here.

data class Point(val lat: Double, val lon: Double)

data class Stop(val id: String, val nameHy: String, val lat: Double, val lon: Double)

data class RouteInfo(val number: String, val color: String, val stops: List<String>, val path: List<Point>)

data class Bus(
    val id: String,
    val number: String,
    val line: String,
    val nextStop: String,
    val lat: Double,
    val lon: Double,
    val load: Double,
    val free: Int,
)

data class Segment(val route: String, val fromStop: String, val toStop: String, val ratio: Double, val path: List<Point>)

data class LiveState(val time: String, val buses: List<Bus>, val segments: List<Segment>)

data class Leg(
    val type: String, // "bus" or "walk"
    val number: String?,
    val fromStop: String,
    val toStop: String,
    val fromHy: String,
    val toHy: String,
    val waitMin: Int,
    val rideMin: Int,
    val freePlaces: Int?,
    val path: List<Point>,
)

data class Notif(val offsetS: Double, val title: String, val text: String, val titleHy: String, val textHy: String)

data class RouteOption(
    val name: String,
    val nameHy: String,
    val totalMin: Int,
    val transfers: Int,
    val freeSeats: Int,
    val trafficRatio: Double,
    val trafficLabel: String,
    val trafficLabelHy: String,
    val legs: List<Leg>,
    val notifications: List<Notif>,
)

data class PlanResponse(val origin: String, val destination: String, val time: String, val options: List<RouteOption>)

data class ChatRequest(val message: String)

data class ChatResponse(val reply: String, val origin: String?, val destination: String?, val options: List<RouteOption>)

data class ChatMsg(val fromUser: Boolean, val text: String)
