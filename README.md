<!--
  <meta:header>
    <meta:licence>
      Copyright (c) 2026, University of Manchester (http://www.manchester.ac.uk/)

      This information is free software: you can redistribute it and/or modify
      it under the terms of the GNU General Public License as published by
      the Free Software Foundation, either version 3 of the License, or
      (at your option) any later version.

      This information is distributed in the hope that it will be useful,
      but WITHOUT ANY WARRANTY; without even the implied warranty of
      MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
      GNU General Public License for more details.

      You should have received a copy of the GNU General Public License
      along with this program.  If not, see <http://www.gnu.org/licenses/>.
    </meta:licence>
  </meta:header>

  AIMetrics: [
      {
      "timestamp": "2026-08-26T13:00:15",
      "name": "Cursor CLI",
      "version": "2026.02.13-41ac335",
      "model": "Claude 4.6 Opus (Thinking)",
      "contribution": {
        "value": 100,
        "units": "%"
        }
      },
      {
      "interval": "2026-10-15T10:30:00/2026-10-15T17:00:00",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.0-rc.2",
      "model": "deepseek-flash",
      "contribution": {
        "value": 2,
        "units": "%"
        }
      },
      {
      "interval": "2026-12-24T06:52:00/2026-12-24T07:40:00",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.2-rc.5",
      "model": "deepseek-flash",
      "contribution": {
        "value": 7,
        "units": "%"
        }
      },
      {
      "interval": "2026-12-27T06:45:13/2026-12-27T07:14:23",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.2-rc.5",
      "model": "deepseek-flash",
      "contribution": {
        "value": 3,
        "units": "%"
        }
      }
    ]
-->

# Calycopis - Execution Broker
A Spring Boot implementation of the IVOA ExecutionBroker service.

This project is named after the <a href="https://en.wikipedia.org/wiki/Calycopis">_Calycopis_</a> genus of butterflies.

<a title="Charles J. Sharp, CC BY-SA 4.0 &lt;https://creativecommons.org/licenses/by-sa/4.0&gt;, via Wikimedia Commons" href="https://commons.wikimedia.org/wiki/File:Trebula_groundstreak_(Calycopis_trebula).jpg"><img width="330" alt="Trebula groundstreak (Calycopis trebula)" src="https://thumb.wikimedia.org/wikipedia/commons/thumb/8/8d/Trebula_groundstreak_%28Calycopis_trebula%29.jpg/330px-Trebula_groundstreak_%28Calycopis_trebula%29.jpg?utm_source=commons.wikimedia.org&utm_campaign=index&utm_content=thumbnail"></a>

Current work on this project is being developed as part of the SKA SRCNet and UKSRC programs.

The broker implements the IVOA ExecutionBroker OpenAPI schema (defined in the
[Calycopis-openapi](https://github.com/ivoa/Calycopis-openapi) project) as a
Spring Boot web application, with a `mock` platform and a `docker` platform that
runs containers via the local Docker/Podman service.

The broker's `/admin` API is defined separately in the
[Calycopis-adminapi](https://github.com/uksrc/Calycopis-adminapi) project. The
broker consumes the generated Spring stubs from that project, and the Python
integration tests use its generated admin client.

See [AGENTS.md](AGENTS.md) for the project structure, build process, and testing details.

See [docs/booking.md](docs/booking.md) for the offer timing contract — what the
broker promises about offer start times and availability windows.

[![Contributor Covenant](https://img.shields.io/badge/Contributor%20Covenant-2.0-4baaaa.svg)](CODE_OF_CONDUCT.md)
