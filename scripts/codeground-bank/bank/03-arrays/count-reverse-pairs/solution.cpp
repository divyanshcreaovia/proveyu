long long cnt_rec(vector<long long>& a, vector<long long>& tmp, int lo, int hi) {
    if (hi - lo < 2) return 0;
    int mid = (lo + hi) / 2;
    long long c = cnt_rec(a, tmp, lo, mid) + cnt_rec(a, tmp, mid, hi);
    int j = mid;
    for (int i = lo; i < mid; i++) {
        while (j < hi && a[i] > 2 * a[j]) j++;
        c += j - mid;
    }
    merge(a.begin() + lo, a.begin() + mid, a.begin() + mid, a.begin() + hi, tmp.begin() + lo);
    copy(tmp.begin() + lo, tmp.begin() + hi, a.begin() + lo);
    return c;
}

long long solve(vector<int>& nums) {
    vector<long long> a(nums.begin(), nums.end()), tmp(nums.size());
    return cnt_rec(a, tmp, 0, a.size());
}
