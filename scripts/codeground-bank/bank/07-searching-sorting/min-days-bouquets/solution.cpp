int solve(vector<int>& bloomDay, int m, int k) {
    int n = bloomDay.size();
    if ((long long)m * k > n) return -1;
    // binary search over the sorted distinct days
    vector<int> days(bloomDay);
    sort(days.begin(), days.end());
    days.erase(unique(days.begin(), days.end()), days.end());
    int lo = 0, hi = (int)days.size() - 1;
    while (lo < hi) {
        int mid = (lo + hi) / 2, day = days[mid];
        long long made = 0;
        int run = 0;
        for (int b : bloomDay) {
            run = b <= day ? run + 1 : 0;
            if (run == k) { made++; run = 0; }
        }
        if (made >= m) hi = mid; else lo = mid + 1;
    }
    return days[lo];
}
