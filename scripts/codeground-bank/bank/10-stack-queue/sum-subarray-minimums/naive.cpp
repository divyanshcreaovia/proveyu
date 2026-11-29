int solve(vector<int>& arr) {
    int n = arr.size();
    long long total = 0;
    for (int i = 0; i < n; i++) {
        int m = arr[i];
        for (int j = i; j < n; j++) {
            m = min(m, arr[j]);
            total += m;
        }
    }
    return (int)(total % 1000000007);
}
