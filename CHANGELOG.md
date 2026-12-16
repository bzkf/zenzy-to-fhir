# Changelog

## [0.2.0](https://github.com/bzkf/zenzy-to-fhir/compare/v0.1.9...v0.2.0) (2026-12-16)


### ⚠ BREAKING CHANGES

* a dose unit without a UCUM mapping, a missing extra units file, or a Dosis that is not a German decimal now fails the mapping. Records without DOSISEINHEIT no longer get "mg".
* MedicationRequest and Medication identifiers and ids are now derived from the Herstellungs-ID instead of NR, as the exports have no NR. Previously published resources get new ids and need to be reloaded. Records without a Herstellungs-ID (therapies ordered but not yet prepared) are no longer mapped. The MDC key "nr" is replaced by "herstellungsId".

### Features

* add Spring Boot Actuator with Prometheus metrics support ([#37](https://github.com/bzkf/zenzy-to-fhir/issues/37)) ([e0d6ce7](https://github.com/bzkf/zenzy-to-fhir/commit/e0d6ce7820113723c14fcf03e75d398d35810609))
* added display value for referenced medication ([#35](https://github.com/bzkf/zenzy-to-fhir/issues/35)) ([48246b3](https://github.com/bzkf/zenzy-to-fhir/commit/48246b3f7aafa65bae1c63a3a120c4db5a62458b))
* import Zenzy .xlsx exports and identify records by Herstellungs-ID ([#39](https://github.com/bzkf/zenzy-to-fhir/issues/39)) ([7ab2e72](https://github.com/bzkf/zenzy-to-fhir/commit/7ab2e729f6ffa2b818ccd440f3d06b5a5665cbf0))


### Bug Fixes

* move dosierung and applikationsart to notes ([#41](https://github.com/bzkf/zenzy-to-fhir/issues/41)) ([0a4fa0e](https://github.com/bzkf/zenzy-to-fhir/commit/0a4fa0ec9fcdd6c8e99518a7e3fbc6d43dd4017c))
* simplify data absent if ingredient is missing ([#38](https://github.com/bzkf/zenzy-to-fhir/issues/38)) ([0d6224b](https://github.com/bzkf/zenzy-to-fhir/commit/0d6224ba2d64a6f374188db4290afe875966b705))
* simplify version and fix dosage ([#40](https://github.com/bzkf/zenzy-to-fhir/issues/40)) ([9ba215c](https://github.com/bzkf/zenzy-to-fhir/commit/9ba215c9095ef4447d3e69bd2ab2607405fe0807))


### Miscellaneous Chores

* **deps:** bumped to medikation 2027 ([#42](https://github.com/bzkf/zenzy-to-fhir/issues/42)) ([63fc151](https://github.com/bzkf/zenzy-to-fhir/commit/63fc151b8f63e1de543c91793d7effee8a177a3f))

## [0.1.9](https://github.com/bzkf/zenzy-to-fhir/compare/v0.1.8...v0.1.9) (2026-03-31)


### Bug Fixes

* snomed as ingredient ([#33](https://github.com/bzkf/zenzy-to-fhir/issues/33)) ([3243f15](https://github.com/bzkf/zenzy-to-fhir/commit/3243f15511dad9f22814075b8750e09970508e59))

## [0.1.8](https://github.com/bzkf/zenzy-to-fhir/compare/v0.1.7...v0.1.8) (2026-03-31)


### Features

* added device for provenance who ([#32](https://github.com/bzkf/zenzy-to-fhir/issues/32)) ([83c8649](https://github.com/bzkf/zenzy-to-fhir/commit/83c8649863c412d205c6b7fb7ce7413a6802e0fb))


### Bug Fixes

* set medication ingredient active status to true ([#30](https://github.com/bzkf/zenzy-to-fhir/issues/30)) ([e247290](https://github.com/bzkf/zenzy-to-fhir/commit/e24729060a21edea12993fd06d4221db376ab137))

## [0.1.7](https://github.com/bzkf/zenzy-to-fhir/compare/v0.1.6...v0.1.7) (2026-03-30)


### Features

* include starter to introduce provenance ([#29](https://github.com/bzkf/zenzy-to-fhir/issues/29)) ([ef327cd](https://github.com/bzkf/zenzy-to-fhir/commit/ef327cdb4f12cc4c223a20f6b827aa222c1020b3))


### Bug Fixes

* **deps:** update dependency io.github.diz-uker:to-fhir to v0.1.5 ([#27](https://github.com/bzkf/zenzy-to-fhir/issues/27)) ([37f32d4](https://github.com/bzkf/zenzy-to-fhir/commit/37f32d4be3c56fdc6bd5db6db55ce13fa4de94c2))

## [0.1.6](https://github.com/bzkf/zenzy-to-fhir/compare/v0.1.5...v0.1.6) (2026-03-29)


### CI/CD

* fhir validation ([#25](https://github.com/bzkf/zenzy-to-fhir/issues/25)) ([946659c](https://github.com/bzkf/zenzy-to-fhir/commit/946659cf01df9baf0c7f9e39824ada13d0e6a6a0))

## [0.1.5](https://github.com/bzkf/zenzy-to-fhir/compare/v0.1.4...v0.1.5) (2026-03-29)


### Features

* use to-fhir lib and added profiles ([#23](https://github.com/bzkf/zenzy-to-fhir/issues/23)) ([42827ce](https://github.com/bzkf/zenzy-to-fhir/commit/42827ce37ebe0cd2171274e34d7ea6564ffdc980))

## [0.1.4](https://github.com/bzkf/zenzy-to-fhir/compare/v0.1.3...v0.1.4) (2026-03-28)


### Features

* support for custom extra wirkstoff mappings ([#22](https://github.com/bzkf/zenzy-to-fhir/issues/22)) ([78a4f27](https://github.com/bzkf/zenzy-to-fhir/commit/78a4f2743a51de0791395a47fd13fafe8719edc7))


### Bug Fixes

* **deps:** update all non-major dependencies ([#13](https://github.com/bzkf/zenzy-to-fhir/issues/13)) ([8e94fa1](https://github.com/bzkf/zenzy-to-fhir/commit/8e94fa11531a430f2261210d879fadedb98af542))
* **deps:** update dependency com.approvaltests:approvaltests to v30 ([#18](https://github.com/bzkf/zenzy-to-fhir/issues/18)) ([82295f1](https://github.com/bzkf/zenzy-to-fhir/commit/82295f159ce488a292bdd143e313a8b8a129eb54))


### Miscellaneous Chores

* **deps:** update all digest updates ([#11](https://github.com/bzkf/zenzy-to-fhir/issues/11)) ([7f5e4da](https://github.com/bzkf/zenzy-to-fhir/commit/7f5e4da0ca7d5634d0c0242d44b485bf3851b4fc))

## [0.1.3](https://github.com/bzkf/zenzy-to-fhir/compare/v0.1.2...v0.1.3) (2026-03-28)


### Features

* implemented status mapping ([#19](https://github.com/bzkf/zenzy-to-fhir/issues/19)) ([f0a416e](https://github.com/bzkf/zenzy-to-fhir/commit/f0a416e4b099f8739b388733053c4b95b1205cea))


### Miscellaneous Chores

* **deps:** update github-actions ([#12](https://github.com/bzkf/zenzy-to-fhir/issues/12)) ([cad402c](https://github.com/bzkf/zenzy-to-fhir/commit/cad402cf60f5aff42ff9769382d41655b187281f))
* **deps:** update github-actions ([#14](https://github.com/bzkf/zenzy-to-fhir/issues/14)) ([6c9ebe1](https://github.com/bzkf/zenzy-to-fhir/commit/6c9ebe151754db0a67ba40ea8c24feb44e2e61af))
* **deps:** update github-actions ([#17](https://github.com/bzkf/zenzy-to-fhir/issues/17)) ([c2dd858](https://github.com/bzkf/zenzy-to-fhir/commit/c2dd858b6f0d258f189e8df9ad2bcea81c0cbb31))

## [0.1.2](https://github.com/bzkf/zenzy-to-fhir/compare/v0.1.1...v0.1.2) (2026-02-16)


### Features

* handle dosis einheit ([#8](https://github.com/bzkf/zenzy-to-fhir/issues/8)) ([e7a6aa5](https://github.com/bzkf/zenzy-to-fhir/commit/e7a6aa5a49ee9b43791ba6acd8df4ea970e15407))


### Bug Fixes

* handle unverduennt correctly ([#10](https://github.com/bzkf/zenzy-to-fhir/issues/10)) ([e82f25f](https://github.com/bzkf/zenzy-to-fhir/commit/e82f25f5132ebb65fbc5485fc1a33e2943e46362))


### Miscellaneous Chores

* **deps:** update miracum/.github action to v1.20.2 ([#7](https://github.com/bzkf/zenzy-to-fhir/issues/7)) ([ad8d95d](https://github.com/bzkf/zenzy-to-fhir/commit/ad8d95d9385d016dcd8cbcc731dde9df7ef7dab2))

## [0.1.1](https://github.com/bzkf/zenzy-to-fhir/compare/v0.1.0...v0.1.1) (2026-02-16)


### Features

* first draft ([303d00e](https://github.com/bzkf/zenzy-to-fhir/commit/303d00efcb7a3303bf2260b5c041249c988bd83d))
* rewire FHIR mapping ([#5](https://github.com/bzkf/zenzy-to-fhir/issues/5)) ([1c75cbf](https://github.com/bzkf/zenzy-to-fhir/commit/1c75cbf264bccc457f3e00fc3f39442d3c19f6d1))


### Documentation

* added readme.md ([#1](https://github.com/bzkf/zenzy-to-fhir/issues/1)) ([c598f2c](https://github.com/bzkf/zenzy-to-fhir/commit/c598f2c9ed4f190a85ca18e819e5175338573962))


### Miscellaneous Chores

* **deps:** update github-actions ([#6](https://github.com/bzkf/zenzy-to-fhir/issues/6)) ([3dce391](https://github.com/bzkf/zenzy-to-fhir/commit/3dce391a3f9ac7c5172634bc4f046ef6bae43411))
