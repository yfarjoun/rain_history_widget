// OpenMeteo.swift
//
// Reference implementation of the data layer for the iOS app + widget.
// Drop into a shared target (App Group target membership: both the app
// and widget extension).
//
// Mirrors the JS in ../../../rain.jsx — buildUrl, fetchRain, searchPlaces.

import Foundation

// MARK: - Models

struct Location: Codable, Identifiable, Equatable {
    let id: String
    let name: String
    let lat: Double
    let lon: Double
    let tz: String

    enum CodingKeys: String, CodingKey { case id, name, lat, lon, tz }
}

struct Config: Codable {
    var locations: [Location]
    var windowDays: Int

    static let `default` = Config(
        locations: [
            Location(id: "sainte-lucie", name: "Sainte-Lucie",
                     lat: 46.13, lon: -74.30, tz: "America/Montreal")
        ],
        windowDays: 14
    )
}

struct LocationData {
    let rain: Double      // mm
    let et: Double        // mm
    var net: Double { rain - et }
}

enum FetchError: Error {
    case http(Int)
    case decode
}

// MARK: - URL construction (mirror of rain.jsx:buildUrl)

enum OpenMeteo {
    static let dailyFields = "precipitation_sum,et0_fao_evapotranspiration"

    static func dataURL(for loc: Location, days: Int) -> URL {
        let past = max(0, days - 1)
        var c = URLComponents(string: "https://api.open-meteo.com/v1/forecast")!
        c.queryItems = [
            URLQueryItem(name: "latitude",  value: String(loc.lat)),
            URLQueryItem(name: "longitude", value: String(loc.lon)),
            URLQueryItem(name: "daily",     value: dailyFields),
            URLQueryItem(name: "past_days", value: String(past)),
            URLQueryItem(name: "forecast_days", value: "1"),
            URLQueryItem(name: "timezone",  value: loc.tz)
        ]
        return c.url!
    }

    static func geocodeURL(query: String) -> URL {
        var c = URLComponents(string: "https://geocoding-api.open-meteo.com/v1/search")!
        c.queryItems = [
            URLQueryItem(name: "name",     value: query),
            URLQueryItem(name: "count",    value: "5"),
            URLQueryItem(name: "language", value: "en"),
            URLQueryItem(name: "format",   value: "json")
        ]
        return c.url!
    }

    // MARK: - Fetch

    private struct DailyResponse: Decodable {
        struct Daily: Decodable {
            let precipitation_sum: [Double?]?
            let et0_fao_evapotranspiration: [Double?]?
        }
        let daily: Daily?
    }

    static func fetch(_ loc: Location, days: Int) async throws -> LocationData {
        let (data, resp) = try await URLSession.shared.data(from: dataURL(for: loc, days: days))
        guard let http = resp as? HTTPURLResponse, http.statusCode == 200 else {
            throw FetchError.http((resp as? HTTPURLResponse)?.statusCode ?? -1)
        }
        let parsed = try JSONDecoder().decode(DailyResponse.self, from: data)
        let rain = (parsed.daily?.precipitation_sum ?? []).compactMap { $0 }.reduce(0, +)
        let et   = (parsed.daily?.et0_fao_evapotranspiration ?? []).compactMap { $0 }.reduce(0, +)
        return LocationData(rain: rain, et: et)
    }

    static func fetchAll(config: Config) async throws -> [String: LocationData] {
        try await withThrowingTaskGroup(of: (String, LocationData).self) { group in
            for loc in config.locations {
                group.addTask { (loc.id, try await fetch(loc, days: config.windowDays)) }
            }
            var out: [String: LocationData] = [:]
            for try await (id, data) in group { out[id] = data }
            return out
        }
    }

    // MARK: - Geocoding

    private struct GeoResponse: Decodable {
        struct Hit: Decodable {
            let id: Int
            let name: String
            let admin1: String?
            let country_code: String?
            let latitude: Double
            let longitude: Double
            let timezone: String?
        }
        let results: [Hit]?
    }

    struct GeoResult: Identifiable {
        let id: String
        let name: String
        let sub: String
        let location: Location
    }

    static func search(_ query: String) async -> [GeoResult] {
        guard !query.trimmingCharacters(in: .whitespaces).isEmpty else { return [] }
        do {
            let (data, _) = try await URLSession.shared.data(from: geocodeURL(query: query))
            let parsed = try JSONDecoder().decode(GeoResponse.self, from: data)
            return (parsed.results ?? []).map { hit in
                let display = [hit.name, hit.admin1].compactMap { $0 }.joined(separator: ", ")
                return GeoResult(
                    id: "geo-\(hit.id)",
                    name: display,
                    sub: hit.country_code ?? "",
                    location: Location(id: "geo-\(hit.id)",
                                       name: display,
                                       lat: hit.latitude,
                                       lon: hit.longitude,
                                       tz: hit.timezone ?? "auto")
                )
            }
        } catch {
            return []
        }
    }
}

// MARK: - Window options

enum WindowDays {
    static let options: [(label: String, days: Int)] = [
        ("1d", 1), ("7d", 7), ("14d", 14), ("30d", 30), ("90d", 90)
    ]
    static let `default`: Int = 14
}
