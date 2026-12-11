# System Architecture

## Overview

The project has two local Java processes:

1. `RestconfClient` constructs HTTP requests using the JDK `HttpClient`.
2. `MockRouter` receives the requests using the JDK `HttpServer`, checks the resource path and method, and updates one in-memory interface entry.

Both processes communicate over HTTP using the loopback address `127.0.0.1`. XML represents the modeled data.

## Request flow

```text
+-----------------------+
|   RestconfClient      |
|   Java HttpClient     |
+-----------+-----------+
            |
            | HTTP + YANG XML
            v
+-----------------------+
|   MockRouter          |
|   Java HttpServer     |
|   Route/method checks |
+-----------+-----------+
            |
            v
+-----------------------+
| In-memory interface   |
| name + description    |
+-----------------------+
```

## Resource model

The YANG module defines:

- `interfaces`: top-level container
- `interface`: list keyed by `name`
- `name`: interface key
- `description`: editable text leaf

## Demonstrated operations

| Method | Resource | Purpose | Expected status |
|---|---|---|---|
| GET | interfaces container | Read collection | 200 |
| POST | interfaces container | Create list entry | 201 |
| GET | keyed interface | Read entry | 200 |
| PUT | description leaf | Replace description | 204 |
| DELETE | keyed interface | Delete entry | 204 |

The demo also checks a duplicate POST (409) and a GET after deletion (404).

## Scope and limitations

This is a deliberately limited teaching mock. It supports one interface entry, a fixed set of paths and plain HTTP on loopback. It is not a general RESTCONF server, does not implement all RFC 8040 behavior, and does not communicate with a physical router. Data is held in memory and disappears when the process stops.
