struct Info { bool ok; int size; long long lo, hi; };
int best_size;

Info walk(TreeNode* node) {
    if (!node) return {true, 0, LLONG_MAX, LLONG_MIN};
    Info l = walk(node->left), r = walk(node->right);
    if (l.ok && r.ok && l.hi < node->val && node->val < r.lo) {
        int size = l.size + r.size + 1;
        best_size = max(best_size, size);
        return {true, size, min(l.lo, (long long) node->val), max(r.hi, (long long) node->val)};
    }
    return {false, 0, 0, 0};
}

int solve(TreeNode* root) {
    best_size = 0;
    walk(root);
    return best_size;
}
