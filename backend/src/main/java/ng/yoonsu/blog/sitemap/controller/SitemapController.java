package ng.yoonsu.blog.sitemap.controller;

import lombok.RequiredArgsConstructor;
import ng.yoonsu.blog.sitemap.service.SitemapService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.xml.stream.XMLStreamException;

@RestController
@RequiredArgsConstructor
public class SitemapController {
    private final SitemapService sitemapService;

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public String getSitemap() throws XMLStreamException {
        return sitemapService.getSitemap();
    }
}
