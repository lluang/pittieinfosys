;; # Lab 9: Dates — COVID-19 in the U.S.
;;
;; *Louis Luangkesorn / IE 0015 — Clojure (Noj & Clay) version of `lab9COVIDdatessolution.Rmd`*

(ns lab9-covid-dates-solution
  {:clay {:quarto {:title "Lab 9: Dates - COVID-19 in the U.S."
                   :author "Louis Luangkesorn"
                   :date "3/26/2020"}}}
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [tablecloth.api :as tc]
            [tech.v3.datatype.functional :as dfn]
            [scicloj.tableplot.v1.plotly :as plotly]
            [scicloj.kindly.v4.kind :as kind])
  (:import [java.time LocalDate LocalDateTime]
           [java.time.format DateTimeFormatter]))

;; ## Loading the JHU CSSE Daily Reports
;;
;; Read daily report CSVs (indices 49–59, matching R's `50:60` for mid-March 2020)
;; from `../data/csse_covid_19_daily_reports`.

(def data-directory "../data/csse_covid_19_daily_reports")

(def data-files
  (->> (io/file data-directory)
       (.listFiles)
       (filter #(str/ends-with? (.getName %) ".csv"))
       (sort-by #(.getName %))))

(defn read-daily-report [f]
  (-> (tc/dataset (.getPath f)
                  {:key-fn keyword
                   :parser-fn {"Last Update" :string
                               "Province/State" :string
                               "Country/Region" :string}})
      (tc/select-columns [(keyword "Province/State")
                          (keyword "Country/Region")
                          (keyword "Last Update")
                          :Confirmed
                          :Deaths
                          :Recovered])))

(def covid-daily-raw
  (->> (subvec (vec data-files) 49 (min 60 (count data-files)))
       (map read-daily-report)
       (apply tc/concat)))

(tc/head covid-daily-raw 5)

;; ## Question 1 (5 pts): Convert date types
;;
;; Parse `"Last Update"` (ISO `YYYY-MM-DDTHH:MM:SS` or `YYYY-MM-DD HH:MM:SS`) into a `LocalDate`.
;;
;; **ANSWER**

(defn parse-update-date [s]
  (when (and (string? s) (>= (count s) 10))
    (LocalDate/parse (subs s 0 10) DateTimeFormatter/ISO_LOCAL_DATE)))

(def covid-daily
  (tc/map-columns covid-daily-raw
                  :datetype
                  [(keyword "Last Update")]
                  parse-update-date))

(-> covid-daily
    (tc/select-columns [(keyword "Last Update") :datetype])
    (tc/head 5))

;; ## Question 2 (6 pts): Filter to U.S. states (excluding cruise ships)
;;
;; Remove rows mentioning `"Princess"` or `"[Cc]ruise"`, and keep only `Country/Region == "US"`.
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Read covid-daily row\"] --> B{\"Country/Region == 'US'?\"}
    B -->|No| X[\"Exclude row\"]
    B -->|Yes| C{\"Province/State matches 'Princess' or '[Cc]ruise'?\"}
    C -->|Yes| X
    C -->|No| D{\"Country/Region matches '[Cc]ruise'?\"}
    D -->|Yes| X
    D -->|No| E[\"Keep row in covid-us-raw\"]")

(def covid-us-raw
  (tc/select-rows
   covid-daily
   (fn [row]
     (let [prov (or (get row (keyword "Province/State")) "")
           ctry (or (get row (keyword "Country/Region")) "")]
       (and (= ctry "US")
            (not (re-find #"Princess" prov))
            (not (re-find #"[Cc]ruise" prov))
            (not (re-find #"[Cc]ruise" ctry)))))))

(tc/head covid-us-raw 5)

;; ## Question 3 (9 pts): SIR conversion and plotting top 6 U.S. states
;;
;; - `Removed = Deaths + Recovered`
;; - `Infected = Confirmed - Deaths - Recovered`
;;
;; **ANSWER**

(def covid-us
  (-> covid-us-raw
      (tc/group-by [(keyword "Province/State") :datetype])
      (tc/aggregate {:Confirmed #(dfn/sum (remove nil? (:Confirmed %)))
                     :Deaths    #(dfn/sum (remove nil? (:Deaths %)))
                     :Recovered #(dfn/sum (remove nil? (:Recovered %)))})
      (tc/map-columns :Removed [:Deaths :Recovered] +)
      (tc/map-columns :Infected [:Confirmed :Deaths :Recovered]
                      (fn [c d r] (- c d r)))
      (tc/order-by [(keyword "Province/State") :datetype])))

;; 3(b) Top 6 states by maximum Confirmed cases:

(def top-states
  (-> covid-us
      (tc/select-rows #(some? (get % (keyword "Province/State"))))
      (tc/group-by [(keyword "Province/State")])
      (tc/aggregate {:Confirmed #(dfn/reduce-max (:Confirmed %))})
      (tc/order-by [:Confirmed] :desc)
      (tc/head 6)))

top-states

;; 3(c) Plot Infected (red) and Removed (blue) over time for the top 6 states:

(let [states (vec (get top-states (keyword "Province/State")))]
  (kind/fragment
   (for [st states]
     (-> covid-us
         (tc/select-rows #(= st (get % (keyword "Province/State"))))
         (plotly/base {:=x :datetype
                       :=title (str "Infected (red) & Removed (blue) — " st)
                       :=x-title "Date"
                       :=y-title "Cases"})
         (plotly/layer-line {:=y :Infected :=mark-color "red" :=name "Infected"})
         (plotly/layer-line {:=y :Removed :=mark-color "blue" :=name "Removed"})))))
