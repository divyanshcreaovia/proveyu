int solve(vector<int>& nums) {
    // best = max over j of prefix[j] - min prefix before j
    long long pre = 0, minPre = 0, best = LLONG_MIN;
    for (int x : nums) {
        pre += x;
        best = max(best, pre - minPre);
        minPre = min(minPre, pre);
    }
    return (int)best;
}
