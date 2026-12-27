# Canadian forecast coverage

GeoMet snapshot at 2026-12-27T15:37:50.462075+00:00. [Sources and method](eccc.md) · [Inputs](../data/eccc/index)

All 847 codes agree across both CSVs and the XML. Zero duplicate codes or omissions. 819 have a verified route and 28 are unavailable through this reader. 30 routed reports lacked temperature and 464 lacked condition text.

| Source jurisdiction | Indexed | Selectable | Unavailable |
|---|---:|---:|---:|
| AB | 71 | 70 | 1 |
| BC | 97 | 94 | 3 |
| HEF | 11 | 0 | 11 |
| MB | 66 | 65 | 1 |
| NB | 35 | 34 | 1 |
| NL | 47 | 47 | 0 |
| NS | 43 | 42 | 1 |
| NT | 29 | 28 | 1 |
| NU | 29 | 26 | 3 |
| ON | 169 | 168 | 1 |
| PE | 6 | 6 | 0 |
| QC | 172 | 169 | 3 |
| SK | 56 | 55 | 1 |
| YT | 16 | 15 | 1 |

HEF denotes BC seasonal highway products. The catalogue displays BC.

Repeated English names · Campbellton, Lloydminster, Tracadie, Westport, Windsor, Woodstock

## Unavailable through GeoMet

| Site | Name | Source | Reason |
|---|---|---|---|
| s0000140 | Eureka | NU | NO_FORECAST |
| s0000206 | Ennadai | NU | NO_FORECAST |
| s0000618 | Ekati (Lac de Gras) | NT | NO_FORECAST |
| s0000821 | Alert | NU | NO_FORECAST |
| s0000846 | Coquihalla Highway - Hope to Merritt | HEF | NO_INDEX_POINT |
| s0000847 | Coquihalla Highway - Merritt to Kamloops | HEF | NO_INDEX_POINT |
| s0000849 | Highway 3 - Hope to Princeton via Allison Pass | HEF | NO_INDEX_POINT |
| s0000850 | Highway 3 - Paulson Summit to Kootenay Pass | HEF | NO_INDEX_POINT |
| s0000851 | Highway 97 - Clinton to 100 Mile House via Begbie Summit | HEF | NO_INDEX_POINT |
| s0000852 | Highway 97 - Pine Pass | HEF | NO_INDEX_POINT |
| s0000853 | Okanagan Connector - Merritt to Kelowna | HEF | NO_INDEX_POINT |
| s0000854 | Sea to Sky - Squamish to Whistler | HEF | NO_INDEX_POINT |
| s0000856 | Trans-Canada Highway - Eagle Pass to Rogers Pass | HEF | NO_INDEX_POINT |
| s0000867 | Yellowhead Highway - Tête Jaune Cache to the Alberta Border | HEF | NO_INDEX_POINT |
| s0000868 | Malahat Highway - Goldstream to Mill Bay | HEF | NO_INDEX_POINT |
| s0000869 | North Mountain | NS | NO_ITEM |
| s0000870 | Obedjiwan | QC | NO_ITEM |
| s0000871 | Sidney | BC | NO_ITEM |
| s0000872 | Kananaskis Village | AB | NO_ITEM |
| s0000873 | Kitchenuhmaykoosib | ON | NO_ITEM |
| s0000874 | Chilanko Forks | BC | NO_ITEM |
| s0000875 | Jim Lake | QC | NO_ITEM |
| s0000876 | Hopewell Rocks Provincial Park | NB | NO_ITEM |
| s0000877 | Overflowing River Provincial Park | MB | NO_ITEM |
| s0000878 | Radisson (Eeyou Istchee Baie-James) | QC | NO_ITEM |
| s0000879 | Summit Lake (Peace River Land District) | BC | NO_ITEM |
| s0000880 | Eagle Plains | YT | NO_ITEM |
| s0000881 | Whitley Lake | SK | NO_ITEM |

## Source differences

Of 844 older GeoJSON codes, 823 overlap, 21 occur only in GeoJSON and 24 occur only in the current index. 518 shared codes have changed English names, jurisdiction or points. The old list never overrides the current index.

**Current index only** · s0000846, s0000847, s0000849, s0000850, s0000851, s0000852, s0000853, s0000854, s0000856, s0000867, s0000868, s0000869, s0000870, s0000871, s0000872, s0000873, s0000874, s0000875, s0000876, s0000877, s0000878, s0000879, s0000880, s0000881

Compare [current names and points](../data/eccc/index/en.csv) with the [older rows](../data/eccc/index/geojson.tsv) by site code.

### Older GeoJSON only

| Site | Name | Province or territory |
|---|---|---|
| s0000021 | North Mountain (Cape Breton) | NS |
| s0000031 | Dempster (Highway) | YT |
| s0000178 | Hunters Point | MB |
| s0000228 | Cassiar | BC |
| s0000263 | Kananaskis (Nakiska Ridgetop) | AB |
| s0000288 | Gouin (Réservoir) | QC |
| s0000292 | Puntzi Mountain | BC |
| s0000309 | Rock River | YT |
| s0000341 | Tetsa River (Provincial Park) | BC |
| s0000389 | Indin River | NT |
| s0000459 | Lanaudière | QC |
| s0000532 | La Grande Rivière | QC |
| s0000536 | Forillon | QC |
| s0000576 | Key Lake | SK |
| s0000580 | Baie-James | QC |
| s0000613 | Pontiac | QC |
| s0000655 | Hopewell | NB |
| s0000680 | Greater Sudbury | ON |
| s0000697 | Big Trout Lake | ON |
| s0000736 | Wabush Lake | NL |
| s0000792 | Victoria (Hartland) | BC |

### GeoMet items excluded from selection

| Item | Name | Updated UTC | Bilingual periods |
|---|---|---|---:|
| ab-34 | Kananaskis (Nakiska Ridgetop) | 2026-12-09T18:05:26Z | 13 |
| bc-42 | Puntzi Mountain | 2026-12-09T18:02:57Z | 13 |
| bc-53 | Tetsa River (Provincial Park) | 2026-12-09T18:05:26Z | 13 |
| bc-59 | Victoria (Hartland) | 2026-12-09T18:23:39Z | 13 |
| bc-6 | Cassiar | 2026-12-09T18:01:58Z | 13 |
| mb-50 | Hunters Point | 2026-12-09T18:02:56Z | 13 |
| nb-8 | Hopewell | 2026-12-09T18:01:10Z | 13 |
| nl-12 | Wabush Lake | 2026-12-09T18:04:54Z | 13 |
| ns-43 | North Mountain (Cape Breton) | 2026-12-09T18:01:46Z | 13 |
| nt-14 | Ekati (Lac de Gras) | 2026-12-27T15:05:19Z | 0 |
| nt-28 | Indin River | 2026-12-09T18:06:53Z | 13 |
| nu-11 | Eureka | 2026-12-27T15:05:19Z | 0 |
| nu-19 | Ennadai | 2026-12-27T15:05:20Z | 0 |
| nu-22 | Alert | 2026-12-27T15:05:20Z | 0 |
| on-124 | Big Trout Lake | 2026-12-09T18:20:28Z | 13 |
| on-40 | Greater Sudbury | 2026-12-09T18:02:39Z | 13 |
| qc-158 | La Grande Rivière | 2026-12-09T18:04:33Z | 13 |
| qc-19 | Pontiac | 2026-12-09T18:04:46Z | 13 |
| qc-67 | Forillon | 2026-12-09T18:02:26Z | 13 |
| qc-69 | Baie-James | 2026-12-09T18:04:48Z | 13 |
| qc-74 | Lanaudière | 2026-12-09T18:02:56Z | 13 |
| qc-a1 | Gouin (Réservoir) | 2026-12-09T18:02:53Z | 13 |
| sk-20 | Key Lake | 2026-12-09T18:02:51Z | 13 |
| yt-4 | Dempster (Highway) | 2026-12-09T18:05:25Z | 13 |
| yt-9 | Rock River | 2026-12-09T18:05:24Z | 13 |
