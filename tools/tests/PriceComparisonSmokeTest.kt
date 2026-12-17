import com.example.deltaai.PriceComparison
import com.example.deltaai.PriceGapStatus

fun main() {
    check(PriceComparison.compare(100, 135).status == PriceGapStatus.ABOVE) { "exact upper threshold must flag" }
    check(PriceComparison.compare(100, 65).status == PriceGapStatus.BELOW) { "exact lower threshold must flag" }
    check(PriceComparison.compare(100, 134).status == PriceGapStatus.WITHIN) { "below threshold must remain within" }
    check(PriceComparison.compare(100, 66).status == PriceGapStatus.WITHIN) { "lower gap just under threshold must remain within" }
    check(PriceComparison.compare(100, 140, confidence = 0.4f).status == PriceGapStatus.LOW_CONFIDENCE) { "low confidence must not flag" }
    check(PriceComparison.compare(null, 100).status == PriceGapStatus.UNKNOWN) { "missing reference price must be unknown" }
    check(PriceComparison.compare(0, 100).status == PriceGapStatus.UNKNOWN) { "zero reference must be unknown" }
    val extreme = PriceComparison.compare(Long.MAX_VALUE, 0)
    check(extreme.absoluteGap == Long.MAX_VALUE) { "absolute gap must avoid overflow" }
    println("PriceComparison smoke tests: 8 checks passed")
}
