int solve(vector<vector<int>>& points) {
    int n = points.size(), arrows = 0, left = n;
    vector<char> burst(n, 0);
    while (left > 0) {
        long long x = LLONG_MAX;
        for (int i = 0; i < n; i++)
            if (!burst[i] && points[i][1] < x) x = points[i][1];
        for (int i = 0; i < n; i++)
            if (!burst[i] && points[i][0] <= x && x <= points[i][1]) { burst[i] = 1; left--; }
        arrows++;
    }
    return arrows;
}
