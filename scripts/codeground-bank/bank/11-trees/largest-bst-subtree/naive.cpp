// check every subtree on its own: O(n * height)
bool valid(TreeNode* node, long long lo, long long hi) {
    if (!node) return true;
    if (node->val <= lo || node->val >= hi) return false;
    return valid(node->left, lo, node->val) && valid(node->right, node->val, hi);
}

int count_nodes(TreeNode* node) {
    return node ? 1 + count_nodes(node->left) + count_nodes(node->right) : 0;
}

int best_naive;

void each(TreeNode* node) {
    if (!node) return;
    if (valid(node, LLONG_MIN, LLONG_MAX)) best_naive = max(best_naive, count_nodes(node));
    each(node->left);
    each(node->right);
}

int solve(TreeNode* root) {
    best_naive = 0;
    each(root);
    return best_naive;
}
