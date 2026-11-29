void paint(vector<vector<int>>& g, int r, int c, int old, int color) {
    if (r < 0 || c < 0 || r >= (int)g.size() || c >= (int)g[0].size() || g[r][c] != old) return;
    g[r][c] = color;
    paint(g, r + 1, c, old, color);
    paint(g, r - 1, c, old, color);
    paint(g, r, c + 1, old, color);
    paint(g, r, c - 1, old, color);
}

vector<vector<int>> solve(vector<vector<int>>& image, int sr, int sc, int color) {
    if (image[sr][sc] != color) paint(image, sr, sc, image[sr][sc], color);
    return image;
}
