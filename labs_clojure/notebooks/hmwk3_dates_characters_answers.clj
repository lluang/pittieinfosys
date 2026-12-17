;; # Homework 3: Dates and Strings
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `hmwk3_DatesCharactersAnswers.Rmd`*

(ns hmwk3-dates-characters-answers
  {:clay {:quarto {:title "Homework 3: Dates and Strings"
                   :author "IE 0015 Information Systems"
                   :date "March 27, 2019"}}}
  (:require [tablecloth.api :as tc]
            [scicloj.metamorph.ml.rdatasets :as rdatasets]
            [scicloj.tableplot.v1.plotly :as plotly]
            [scicloj.kindly.v4.kind :as kind])
  (:import [java.time LocalDate LocalTime LocalDateTime]
           [java.time.format DateTimeFormatter]))

;; Load `beaver1` and `beaver2` datasets from `rdatasets`.

(def beaver1 (rdatasets/datasets-beaver1beavers))
(def beaver2 (rdatasets/datasets-beaver2beavers))

(tc/info beaver1)
(tc/info beaver2)

;; ## Question 1 (4 pts): Working with dates
;;
;; Add `day` to December 31, 1989 (so January 1, 1990 = day 1) and find unique dates.
;;
;; **ANSWER**

(def origin-date (LocalDate/of 1989 12 31))

(defn add-obsdate [ds]
  (tc/map-columns ds :obsdate [:day]
                  (fn [d] (.plusDays origin-date (long d)))))

(def beaver1-dated (add-obsdate beaver1))
(def beaver2-dated (add-obsdate beaver2))

{:beaver1-dates (distinct (:obsdate beaver1-dated))
 :beaver2-dates (distinct (:obsdate beaver2-dated))}

;; ## Question 2 (16 pts): Combine date and 24-hour clock time into a timestamp & plot temperature
;;
;; Zero-pad `time` to 4 digits (`HHmm`), parse as `LocalTime`, and combine with `obsdate`
;; into a `LocalDateTime`.
;;
;; ### 2(b) Process Map
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Start with beaver dataset (obsdate, integer time)\"] --> B[\"Left-pad integer time with leading zeros to 4 digits ('%04d')\"]
    B --> C[\"Parse 4-digit string as LocalTime ('HHmm')\"]
    C --> D[\"Combine obsdate (LocalDate) + time1 (LocalTime) -> LocalDateTime timestamp\"]
    D --> E[\"Plot temp vs timestamp for Beaver 1 and Beaver 2\"]")

(def hhmm-fmt (DateTimeFormatter/ofPattern "HHmm"))

(defn add-timestamp [ds]
  (-> ds
      (tc/map-columns :time1 [:time]
                      (fn [t] (LocalTime/parse (format "%04d" (long t)) hhmm-fmt)))
      (tc/map-columns :timestamp [:obsdate :time1]
                      (fn [^LocalDate d ^LocalTime t] (LocalDateTime/of d t)))))

(def beaver1-ts (add-timestamp beaver1-dated))
(def beaver2-ts (add-timestamp beaver2-dated))

(tc/head beaver1-ts 6)
(tc/head beaver2-ts 6)

;; Plot Beaver 1 and Beaver 2 body temperature over time:

(-> beaver1-ts
    (plotly/base {:=x :timestamp
                  :=y :temp
                  :=title "Beaver 1 Body Temperature Over Time"
                  :=x-title "Time of Observation"
                  :=y-title "Temp (C)"})
    (plotly/layer-line))

(-> beaver2-ts
    (plotly/base {:=x :timestamp
                  :=y :temp
                  :=title "Beaver 2 Body Temperature Over Time"
                  :=x-title "Time of Observation"
                  :=y-title "Temp (C)"})
    (plotly/layer-line))

;; ## Questions 3–7: Titanic Dataset
;;
;; Load `../data/titanictrain.csv`.

(def titanic
  (tc/dataset "../data/titanictrain.csv" {:key-fn keyword}))

;; ## Question 3 (2 pts): Filter female Queenstown passengers under age 19
;;
;; ### 3(a) Flowchart
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Read Titanic passenger row\"] --> B{\"Embarked == 'Q'?\"}
    B -->|No| X[\"Exclude row\"]
    B -->|Yes| C{\"Sex == 'female'?\"}
    C -->|No| X
    C -->|Yes| D{\"Age is known and Age < 19?\"}
    D -->|No| X
    D -->|Yes| E[\"Select passenger Name\"]")

(-> titanic
    (tc/select-rows (fn [row]
                      (and (= "Q" (:Embarked row))
                           (= "female" (:Sex row))
                           (number? (:Age row))
                           (< (:Age row) 19))))
    (tc/select-columns [:Name :Age :Sex :Embarked]))

;; ## Question 4 (8 pts): Histogram of Titanic ages in 5-year bins separated by Sex
;;
;; **ANSWER**

(let [titanic-ages (tc/select-rows titanic #(number? (:Age %)))]
  (kind/fragment
   (for [sex ["female" "male"]]
     (-> titanic-ages
         (tc/select-rows #(= sex (:Sex %)))
         (plotly/base {:=x :Age
                       :=title (str "Distribution of Age of Titanic Passengers (" sex ")")
                       :=x-title "Age"
                       :=y-title "Number of passengers"})
         (plotly/layer-histogram {:=histogram-nbins 16})))))

;; ## Questions 5 & 6 (16 pts): Extract passenger titles using regex
;;
;; 1. Find the comma after the last name.
;; 2. The title starts two characters after the comma (`", "`).
;; 3. The title ends with a period (`.`).
;;
;; ### Question 5: Process Map
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Read passenger Name string\"] --> B[\"Find comma and space ', ' after last name\"]
    B --> C[\"Start 2 characters after comma\"]
    C --> D[\"Match capitalized word ending in period '.'\"]
    D --> E[\"Extract matched substring as Title\"]")

(defn get-title [passenger-name]
  (when passenger-name
    (second (re-find #", ([A-Z][a-z]*\.)" passenger-name))))

(def titanic-titled
  (tc/map-columns titanic :Title [:Name] get-title))

(-> titanic-titled
    (tc/select-columns [:Name :Title])
    (tc/head 6))

;; Unique titles:

(distinct (:Title titanic-titled))

;; ## Question 7 (4 pts): Count passengers per title
;;
;; **ANSWER**

(-> titanic-titled
    (tc/group-by [:Title])
    (tc/aggregate {:count tc/row-count})
    (tc/order-by [:count] :desc))
