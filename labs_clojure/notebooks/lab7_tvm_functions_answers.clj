;; # Lab 7: Time Value of Money Functions
;;
;; *Louis Luangkesorn / IE 0015 — Clojure (Noj & Clay) version of `lab7TVMFunctionsAnswers.Rmd`*

(ns lab7-tvm-functions-answers
  {:clay {:quarto {:title "Lab 7: Functions (Time Value of Money)"
                   :author "Louis Luangkesorn"
                   :date "February 21/22, 2020"}}}
  (:require [tablecloth.api :as tc]
            [scicloj.kindly.v4.kind :as kind]))

;; ## Investment Projects
;;
;; Each investment has a discount rate `r`, upfront `investment`, annual `paymentvalue`,
;; and horizon in `years`.

(def projects
  (tc/dataset
   {:project      ["A" "B" "C" "D" "E"]
    :r            [0.10 0.12 0.08 0.08 0.12]
    :investment   [3 4 5 3 3]
    :paymentvalue [1 1 2 1.5 1]
    :years        [5 8 5 4 6]}))

projects

;; ## Time Value of Money
;;
;; $$PV = \frac{FV}{(1 + r)^t}, \qquad FV = PV (1 + r)^t$$

;; ## Question 1 (2 pts): Write TVM functions
;;
;; ### 1(a) Present Value (PV) Flowchart
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Inputs: FV, r, t\"] --> B[\"Compute discount base: 1 + r\"]
    B --> C[\"Raise to power t: (1 + r)^t\"]
    C --> D[\"Divide FV by (1 + r)^t\"]
    D --> E[\"Return PV\"]")

(defn pvm
  "Calculates Present Value (PV) given:
  - fv: Future value
  - r:  Interest / discount rate per period
  - t:  Number of time periods"
  [fv r t]
  (/ (double fv) (Math/pow (+ 1.0 r) t)))

(defn fvm
  "Calculates Future Value (FV) given:
  - pv: Present value
  - r:  Interest rate per period
  - t:  Number of time periods"
  [pv r t]
  (* (double pv) (Math/pow (+ 1.0 r) t)))

;; 1(d) Present value of $1,000 paid in 25 years at 8.53%, and
;; 1(e) Future value of $1,200 invested for 2 years at 8%:

{:pv-1000 (pvm 1000 0.0853 25)
 :fv-1200 (fvm 1200 0.08 2)}

;; ## Question 2 (4 pts): Bond valuation
;;
;; ### 2(a) Bond Present Value Flowchart
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Inputs: payment, npayments, payout, maturitytime, r\"] --> B[\"For each period t in 1..npayments, call pvm(payment, r, t)\"]
    B --> C[\"Sum all discounted coupon payments -> payment-pv\"]
    A --> D[\"Call pvm(payout, r, maturitytime) -> payout-pv\"]
    C --> E[\"Add payment-pv + payout-pv\"]
    D --> E
    E --> F[\"Return total Bond PV\"]")

(defn bond-value
  "Calculates the present value of a bond given:
  - payment:      Regular periodic coupon payment
  - npayments:    Number of regular payments over the life of the bond
  - payout:       Final face-value payout at maturity
  - maturitytime: Number of periods until maturity
  - r:            Interest / discount rate per period"
  [payment npayments payout maturitytime r]
  (let [payment-pv (reduce + 0.0 (map #(pvm payment r %) (range 1 (inc npayments))))
        payout-pv  (pvm payout r maturitytime)]
    (+ payment-pv payout-pv)))

;; 2(c) Bond with $100 annual payments for 3 years, $1,000 maturity payout at year 3, r = 10%:

(bond-value 100 3 1000 3 0.10)

;; ## Question 3 (4 pts): Value of projects
;;
;; Calculate the Net Present Value (NPV) of each project (present value of cash flows minus
;; upfront investment) and determine the best combination within an $8 million budget.
;;
;; **ANSWER**

(def project-values
  (tc/add-column projects
                 :npv
                 (map (fn [row]
                        (- (bond-value (:paymentvalue row)
                                       (:years row)
                                       0
                                       (:years row)
                                       (:r row))
                           (:investment row)))
                      (tc/rows projects :as-maps))))

(tc/order-by project-values [:npv] :desc)

;; **Conclusion:** Within an $8 million budget, **Projects C ($5M) and D ($3M)** together
;; cost exactly $8M and yield the highest total Net Present Value.
