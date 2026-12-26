# Stage 1 audit

All three source files and four test files under src and test are in scope, including the test runner (616 lines). These findings require independent verification before edits.

## 1. Encoded map keys stay encoded

`src/cljdebbugs/request.clj:127` (bug)

For a found field typed as Apache Map, supply an item with an xsd:base64Binary key Q2Fmw6k= and an xsi:nil='true' value. get-status returns {"Q2Fmw6k=" true} instead of {"Café" true}. The key path reads the first raw content node and bypasses field-content. Confirm with an encoded key alongside a plain key.

## 2. Array metadata is a stringified map

`test/cljdebbugs/request_test.clj:21` (test fixture)

The fixture uses soapenc:Array as an attribute with a map value. The serializer emits the map as text instead of setting soapenc:arrayType on the response. The assertion checks direct item extraction and can fail. Inspect the emitted attributes before correcting the fixture.

## 3. Two inputs share one expected XML tree

`test/cljdebbugs/primitive_test.clj:35-58` (duplication)

The scalar severity and singleton vector cases repeat the same four query nodes. Share the expected element while preserving both inputs and assertions. They exercise different branches.

No unfailable tests, redundant wrappers, comments restating code, confirmed dead paths or fixed sleeps found. The no-argument CLI sample is documented and tested. Legacy SOAP type names support fixtures with unbound prefixes. The request helper sets headers and serializes the envelope.
