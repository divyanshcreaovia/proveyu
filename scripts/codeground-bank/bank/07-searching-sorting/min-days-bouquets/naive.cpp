int solve(vector<int>& bloomDay, int m, int k) {
    vector<int> days(bloomDay);
    sort(days.begin(), days.end());
    days.erase(unique(days.begin(), days.end()), days.end());
    for (int day : days) {
        int made = 0, run = 0;
        for (int b : bloomDay) {
            run = b <= day ? run + 1 : 0;
            if (run == k) { made++; run = 0; }
        }
        if (made >= m) return day;
    }
    return -1;
}
