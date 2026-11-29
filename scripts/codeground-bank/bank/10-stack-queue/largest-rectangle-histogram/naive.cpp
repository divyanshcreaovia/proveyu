int solve(vector<int>& heights) {
    int n = heights.size();
    long long best = 0;
    for (int i = 0; i < n; i++) {  // the widest rectangle as tall as bar i
        int l = i, r = i;
        while (l > 0 && heights[l - 1] >= heights[i]) l--;
        while (r + 1 < n && heights[r + 1] >= heights[i]) r++;
        best = max(best, (long long)heights[i] * (r - l + 1));
    }
    return (int)best;
}
