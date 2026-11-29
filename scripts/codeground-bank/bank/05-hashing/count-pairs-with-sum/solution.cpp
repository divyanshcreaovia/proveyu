long long solve(vector<int>& nums, int target) {
    vector<long long> a(nums.begin(), nums.end());
    sort(a.begin(), a.end());
    long long total = 0;
    int l = 0, r = (int) a.size() - 1;
    while (l < r) {
        long long s = a[l] + a[r];
        if (s < target) l++;
        else if (s > target) r--;
        else if (a[l] == a[r]) {
            long long k = r - l + 1;
            total += k * (k - 1) / 2;
            break;
        } else {
            long long cl = 1, cr = 1;
            while (l + 1 < r && a[l + 1] == a[l]) l++, cl++;
            while (r - 1 > l && a[r - 1] == a[r]) r--, cr++;
            total += cl * cr;
            l++; r--;
        }
    }
    return total;
}
