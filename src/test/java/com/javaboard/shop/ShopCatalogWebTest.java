package com.javaboard.shop;

import com.javaboard.shop.domain.ShopCategory;
import com.javaboard.shop.domain.ShopProduct;
import com.javaboard.shop.repository.ShopCategoryRepository;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.support.WebIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/** Visitors browse the shop's pages and the app's catalog API without signing in; hidden products stay hidden. */
class ShopCatalogWebTest extends WebIntegrationTest {

    @Autowired
    private ShopCategoryRepository categories;

    @Autowired
    private ShopProductRepository products;

    private ShopCategory servers;
    private ShopProduct rackServer;
    private ShopProduct hidden;

    @BeforeEach
    void catalog() {
        products.deleteAll();
        categories.deleteAll();
        servers = categories.save(new ShopCategory("서버", 1));
        var parts = categories.save(new ShopCategory("부품", 2));
        rackServer = new ShopProduct(servers.getId(), "1U 랙 서버", "랙 서버 설명", 1_890_000, 0, 5);
        rackServer.offerInstallation(150_000L);
        rackServer = products.save(rackServer);
        products.save(new ShopProduct(parts.getId(), "ECC 메모리 32GB", "메모리 설명", 210_000, 3_000, 0));
        hidden = new ShopProduct(servers.getId(), "숨긴 서버", "숨김", 1, 0, 1);
        hidden.setVisible(false);
        hidden = products.save(hidden);
    }

    @Test
    void visitorsSeeVisibleProductsByCategory() throws Exception {
        var all = send(htmlRequest("/shop"));
        assertThat(all.statusCode()).isEqualTo(200);
        assertThat(all.body()).contains("1U 랙 서버", "1,890,000원", "설치 가능", "ECC 메모리 32GB", "품절", "부품")
                .doesNotContain("숨긴 서버");

        // The shop's own stylesheet, with its content hash, open to visitors.
        var css = java.util.regex.Pattern.compile("/site-ui/shop/shop-[0-9a-f]+\\.css").matcher(all.body());
        assertThat(css.find()).isTrue();
        assertThat(send(request(css.group())).statusCode()).isEqualTo(200);

        var onlyServers = send(htmlRequest("/shop?category=" + servers.getId()));
        assertThat(onlyServers.body()).contains("1U 랙 서버").doesNotContain("ECC 메모리 32GB");
    }

    @Test
    void theSearchMatchesPartOfTheNameAndTreatsWildcardsAsText() throws Exception {
        assertThat(send(htmlRequest("/shop?q=%EB%9E%99")).body()).contains("1U 랙 서버").doesNotContain("ECC 메모리");
        assertThat(send(htmlRequest("/shop?q=%25")).body()).contains("상품이 없습니다.");
    }

    @Test
    void aProductPageShowsItsPriceAndInstallationOption() throws Exception {
        var page = send(htmlRequest("/shop/items/" + rackServer.getId()));
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("1U 랙 서버", "1,890,000원", "설치까지", "+150,000원", "랙 서버 설명");
        assertThat(send(htmlRequest("/shop/items/" + hidden.getId())).statusCode()).isEqualTo(404);
    }

    @Test
    void theAppReadsTheSameCatalogAsJson() throws Exception {
        var list = send(request("/shop/api/v1/products?category=" + servers.getId()));
        assertThat(list.statusCode()).isEqualTo(200);
        assertThat(list.body()).contains("\"name\":\"1U 랙 서버\"", "\"installAvailable\":true", "\"hasNext\":false",
                "\"page\":1", "\"totalPages\":1", "\"total\":1").doesNotContain("숨긴 서버", "랙 서버 설명");
        assertThat(send(request("/shop/api/v1/products?page=0&category=" + servers.getId())).body())
                .contains("\"page\":1", "1U 랙 서버");
        assertThat(send(request("/shop/api/v1/products?page=2&category=" + servers.getId())).body())
                .contains("\"items\":[]", "\"page\":2").doesNotContain("1U 랙 서버");

        var item = send(request("/shop/api/v1/products/" + rackServer.getId()));
        assertThat(item.body()).contains("\"installFee\":150000", "\"description\":\"랙 서버 설명\"");
        assertThat(send(request("/shop/api/v1/products/" + hidden.getId())).statusCode()).isEqualTo(404);
        assertThat(send(request("/shop/api/v1/categories")).body()).contains("서버", "부품");
    }
}
