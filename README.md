<p align="center"><img src="docs/assets/banner.png" alt="cljdebbugs: A Clojure client for the Debbugs bug tracker used by GNU projects" width="880"></p>
<p align="center"><strong>A Clojure client for the Debbugs bug tracker used by GNU projects</strong></p>
<p align="center"><a href="LICENSE"><img src="https://img.shields.io/github/license/conao3/clojure-cljdebbugs" alt="License"></a> <a href="https://github.com/conao3/clojure-cljdebbugs/stargazers"><img src="https://img.shields.io/github/stars/conao3/clojure-cljdebbugs?style=flat" alt="GitHub stars"></a></p>
<p align="center"><a href="#installation">Install</a> | <a href="#usage">Usage</a> | <a href="#api-reference">API Reference</a> | <a href="#license">License</a></p>
<h1>cljdebbugs</h1>

A Clojure client library for the [Debbugs](https://debbugs.gnu.org/) bug tracking system.

Debbugs is the bug tracking system used by GNU projects, including GNU Emacs. This library provides a clean interface to query bugs and retrieve their status via the SOAP API.

## Requirements

- Java 11 or newer
- Clojure CLI for the examples and build

## Installation

Clone this repository and add it to your application's `deps.edn`:

```clojure
{:deps
 {io.github.conao3/cljdebbugs {:local/root "/path/to/clojure-cljdebbugs"}}}
```

## Usage

```clojure
(require '[cljdebbugs.request :as debbugs])

;; Use the SOAP endpoint, not the WSDL document URL.
(def gnu-url "https://debbugs.gnu.org/cgi/soap.cgi")

(debbugs/get-bugs gnu-url {:package "emacs"
                          :severity ["normal" "important"]})
;; => ("16469" "71284" ...)

(debbugs/get-status gnu-url ["16469" "71284"])
;; => ({:bug_num ("16469"), :package ("emacs"), :subject ("...")} ...)

(debbugs/newest-bugs gnu-url 10)
;; => Bug IDs as strings, newest first as returned by the server
```

These operations query a public tracker. The examples make live requests;
the development tests use only synthetic SOAP responses.

### Command line

From the checkout:

```bash
clojure -M -m cljdebbugs.main --help
clojure -M -m cljdebbugs.main bugs emacs
clojure -M -m cljdebbugs.main status 16469 71284
clojure -M -m cljdebbugs.main newest 10
```

The commands use the GNU tracker and print Clojure data. With no command,
the original sample status lookup still runs.

## API Reference

All functions below are in `cljdebbugs.request`. Pass the instance's SOAP
endpoint as `url`.

- `get-bugs [url query]` returns a sequence of bug ID strings. Use scalar
  values for single filters or a collection for repeated filters.
- `get-status [url ids]` returns a sequence of status maps in server response
  order. IDs can be strings or integers. Missing bugs may be absent from the
  response, and empty input returns an empty sequence without a request.
  Values typed `xsd:base64Binary` are decoded as UTF-8 text.
- `newest-bugs [url amount]` returns up to `amount` recently filed bug IDs
  as strings, in server response order. The count must be a positive 32-bit
  integer. The instance must support the `newest_bugs` SOAP operation.

A valid response with no results returns an empty sequence. SOAP faults
throw an exception with `:fault-code`, `:fault-string`, and the HTTP
`:status` in `ex-data`. Ordinary HTTP errors are passed through from the
HTTP client.

## Development

```bash
clojure -X:test
clj-kondo --lint src test
clojure -T:build uberjar
```

See the checked-in WSDL files under `resources/` for the SOAP definitions.

## License

See [LICENSE](LICENSE).

## Related Projects

- [debbugs.el](https://elpa.gnu.org/packages/debbugs.html) - Emacs Lisp interface to Debbugs
- [Debbugs Documentation](https://debbugs.gnu.org/Developer.html) - Official Debbugs developer documentation
