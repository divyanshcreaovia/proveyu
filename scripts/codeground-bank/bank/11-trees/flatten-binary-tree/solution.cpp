TreeNode* prev_node;

void go(TreeNode* node) {  // reverse preorder: right, left, node
    if (!node) return;
    go(node->right);
    go(node->left);
    node->right = prev_node;
    node->left = nullptr;
    prev_node = node;
}

TreeNode* solve(TreeNode* root) {
    prev_node = nullptr;
    go(root);
    return root;
}
