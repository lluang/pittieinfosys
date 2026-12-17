;; # Lab 4: Character Strings
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `lab4CharactersAnswers.Rmd`*

(ns lab4-characters-answers
  {:clay {:quarto {:title "Lab 4: Character Strings"
                   :author "IE 0015 Information Systems"
                   :date "01/25/2017"}}}
  (:require [tablecloth.api :as tc]
            [scicloj.kindly.v4.kind :as kind]))

;; Load the Titanic dataset. (Note: `../data/titanictrain.csv` is used in this repository;
;; the passenger name column is `:Name`.)

(def titanic
  (tc/dataset "../data/titanictrain.csv" {:key-fn keyword}))

;; ## Question 1 (3 pts)
;;
;; The Titanic accident occurred at a time when people were identified by their titles.
;; In the Titanic data, how do you identify the title (`Mr.`, `Mrs.`, `Miss.`, etc.) of a person?
;; Draw a process map.
;;
;; **ANSWER**
;;
;; 1. Look in the name field and find the comma after the last name.
;; 2. The title starts two characters after the comma (skipping the comma and space).
;; 3. The title ends with a period (`.`).

(kind/mermaid
 "flowchart TD
    A[\"Read passenger Name string\"] --> B[\"Find comma ',' after last name\"]
    B --> C[\"Advance 2 characters past ', '\"]
    C --> D[\"Match letters/spaces up to period '.'\"]
    D --> E[\"Extract matched substring as Title\"]")

;; ## Question 2 (6 pts)
;;
;; Read in the Titanic data and extract the title of each person. Make a list of unique titles.
;;
;; **ANSWER**

(defn extract-title
  "Extracts the honorific title (e.g., \"Mr.\", \"Mrs.\", \"the Countess.\") from a Titanic passenger name."
  [passenger-name]
  (when passenger-name
    (second (re-find #",\s+([A-Za-z ]+\.)" passenger-name))))

(def titanic-with-title
  (tc/add-column titanic :Title (map extract-title (:Name titanic))))

;; Unique titles found in the dataset:

(-> titanic-with-title
    (tc/unique-by :Title)
    (tc/select-columns [:Title]))

;; ## Question 3 (1 pt)
;;
;; How many passengers have each title?
;;
;; **ANSWER**

(-> titanic-with-title
    (tc/group-by [:Title])
    (tc/aggregate {:count tc/row-count})
    (tc/order-by [:count] :desc))
